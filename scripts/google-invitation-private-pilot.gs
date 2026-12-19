/**
 * Independent owner-authorized Apps Script; never deploy this into the
 * ordinary NAXA sender project. Required Script Properties:
 * PILOT_INVITE_SECRET, PILOT_INVITE_RECIPIENT, PILOT_INVITE_ORIGIN,
 * PILOT_INVITE_END_EPOCH_MS. Never reset PILOT_INVITE_STATE during the pilot.
 */
function doPost(e) {
  var lock=LockService.getScriptLock(),locked=false;
  function response(data) {
    return ContentService.createTextOutput(JSON.stringify(data)).setMimeType(ContentService.MimeType.JSON);
  }
  function safeEqual(a,b) {
    if(!a||!b||a.length!==b.length)return false;
    var mismatched=0;for(var i=0;i<a.length;i++)mismatched|=a.charCodeAt(i)^b.charCodeAt(i);
    return mismatched===0;
  }
  try{
    var body=e&&e.postData&&e.postData.contents;
    if(typeof body!=="string"||body.length>5000)return response({sent:false,error:"invalid_request"});
    var data=JSON.parse(body);
    var props=PropertiesService.getScriptProperties();
    var end=Number(props.getProperty("PILOT_INVITE_END_EPOCH_MS"));
    var origin=props.getProperty("PILOT_INVITE_ORIGIN");
    var recipient=props.getProperty("PILOT_INVITE_RECIPIENT");
    if(!safeEqual(typeof data.secret==="string"?data.secret:"",props.getProperty("PILOT_INVITE_SECRET")) ||
        !Number.isSafeInteger(end)||end<=Date.now() ||
        typeof recipient!=="string"||!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(recipient)||
        (data.action!=="status"&&data.to!==recipient) || !/^https:\/\/[a-z0-9.-]+$/.test(origin||"") ||
        !/^naxa-access-inv-[a-f0-9-]{36}-[a-f0-9-]{36}$/.test(data.idempotencyKey||"") ||
        (data.action!==undefined&&data.action!=="status"))
      return response({sent:false,error:"not_allowed"});
    if(data.action==="status"){
      if(Object.keys(data).sort().join(",")!=="action,idempotencyKey,secret")
        return response({status:"unknown"});
      lock.waitLock(10000);locked=true;
      if(end<=Date.now())return response({status:"unknown"});
      var prior=props.getProperty("PILOT_INVITE_STATE");
      return response(prior==="accepted:"+data.idempotencyKey?
        {status:"accepted",idempotencyKey:data.idempotencyKey}:{status:"unknown"});
    }
    if(typeof data.text!=="string" ||data.subject!=="Votre invitation NAXA+")
      return response({sent:false,error:"not_allowed"});
    var match=data.text.match(/https:\/\/[a-z0-9.-]+\/invitation\/acces#token=[0-9a-f]{64}(?![\s\S])/);
    if(!match||!match[0].startsWith(origin+"/invitation/acces#token="))
      return response({sent:false,error:"invalid_link"});
    lock.waitLock(10000);locked=true;
    if(end<=Date.now())return response({sent:false,error:"not_allowed"});
    var state=props.getProperty("PILOT_INVITE_STATE");
    if(state==="accepted:"+data.idempotencyKey)return response({sent:true,alreadySent:true});
    if(state)return response({sent:false,error:"pilot_attempt_closed"});
    // Claim *before* the provider call. A lost/ambiguous acknowledgement
    // follows a fail-closed rule: never send a second message.
    props.setProperty("PILOT_INVITE_STATE","attempted:"+data.idempotencyKey);
    MailApp.sendEmail(recipient,"Votre invitation NAXA+","Bonjour, vous êtes invité(e) à accéder à NAXA+.\n\nConsulter et accepter mon invitation\n"+match[0],{name:"NAXA+"});
    props.setProperty("PILOT_INVITE_STATE","accepted:"+data.idempotencyKey);
    return response({sent:true,alreadySent:false});
  }catch(_){return response({sent:false,error:"provider_unconfirmed"});}
  finally{if(locked)lock.releaseLock();}
}

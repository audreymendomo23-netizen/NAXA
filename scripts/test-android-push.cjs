const test = require('node:test')
const assert = require('node:assert/strict')
const { generateKeyPairSync } = require('node:crypto')
const { readFileSync } = require('node:fs')
const ts = require('typescript')
const code = ts.transpileModule(readFileSync('src/lib/firebase/fcm.ts','utf8'), {
  compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}
}).outputText

test('Push Android • destinataire, projet et suppression du seul jeton expiré', async () => {
  const { privateKey } = generateKeyPairSync('rsa',{modulusLength:2048})
  const env = {FIREBASE_SERVICE_ACCOUNT_JSON:JSON.stringify({
    project_id:'fixture',client_email:'test@example.invalid',
    private_key:privateKey.export({type:'pkcs8',format:'pem'})
  })}
  const calls=[], removed=[]
  const http=async (url,request)=>{
    if(url==='https://oauth2.googleapis.com/token') return Response.json({access_token:'local'})
    const {message}=JSON.parse(request.body)
    calls.push({url,message})
    if(message.token==='expired') return Response.json({error:{details:[{errorCode:'UNREGISTERED'}]}},{status:404})
    if(message.token==='other') return Response.json({error:{message:'unknown project'}},{status:404})
    return Response.json({name:'local'})
  }
  const api={}
  new Function('exports','require','process','fetch',code)(api,require,{env},http)
  const db={from(name){
    assert.equal(name,'naxa_fcm_tokens')
    return {
      select:()=>({eq:(key,value)=>{
        assert.deepEqual([key,value],['user_id','client-a'])
        return {data:['active','expired','other'].map(token=>({token}))}
      }}),
      delete:()=>({eq:(key,value)=>({eq:(key2,value2)=>removed.push([key,value,key2,value2])})})
    }
  }}
  const send=()=>api.sendFcmToUser(db,'client-a',{title:'Alerte',body:'Test',url:'/notifications',tag:'test'})
  env.FIREBASE_PROJECT_ID='autre'
  assert.equal((await send()).failed,3)
  assert.equal(calls.length,0)
  env.FIREBASE_PROJECT_ID='fixture'
  assert.deepEqual(await send(),{sent:1,failed:2,configured:true})
  assert.equal(calls.length,3)
  for(const {url,message} of calls) {
    assert.equal(url,'https://fcm.googleapis.com/v1/projects/fixture/messages:send')
    assert.equal(message.data.recipient,'client-a')
    assert.equal(message.notification,undefined)
  }
  assert.deepEqual(removed,[['token','expired','user_id','client-a']])
})

test('FCM diagnostic validates permissions without delivering or using a registered device', async () => {
  const { privateKey } = generateKeyPairSync('rsa',{modulusLength:2048})
  const account={project_id:'fixture',client_email:'test@example.invalid',private_key:privateKey.export({type:'pkcs8',format:'pem'})}
  const env={FIREBASE_SERVICE_ACCOUNT_JSON:JSON.stringify(account),FIREBASE_PROJECT_ID:'fixture'}
  const calls=[]
  const api={}
  new Function('exports','require','process','fetch',code)(api,require,{env},async(url,request)=>{
    calls.push(url)
    if(url==='https://oauth2.googleapis.com/token') return Response.json({access_token:'local'})
    assert.equal(url,'https://fcm.googleapis.com/v1/projects/fixture/messages:send')
    const body=JSON.parse(request.body)
    assert.equal(body.validate_only,true)
    assert.equal(body.message.topic,'naxa-qualification-probe')
    assert.equal(body.message.token,undefined)
    return Response.json({name:'validation-only'})
  })
  assert.deepEqual(await api.probeFcmConfiguration(),{configured:true,oauthReady:true,validationReady:true})
  assert.equal(calls.length,2)
  env.FIREBASE_PROJECT_ID='wrong'
  assert.deepEqual(await api.probeFcmConfiguration(),{configured:false,oauthReady:false,validationReady:false})
  env.FIREBASE_PROJECT_ID='fixture'
  env.FIREBASE_SERVICE_ACCOUNT_JSON=JSON.stringify({...account,token_uri:'https://invalid.example/token'})
  assert.deepEqual(await api.probeFcmConfiguration(),{configured:false,oauthReady:false,validationReady:false})
  assert.equal(calls.length,2)
})

test('FCM secret diagnostic identifies binding and format failures without returning any secret', () => {
  const env = {}
  const api = {}
  new Function('exports','require','process','fetch',code)(api,require,{env},()=>{throw Error('unexpected network')})
  const account={project_id:'fixture',client_email:'test@example.invalid',private_key:'private fixture'}
  assert.equal(api.fcmConfigurationReason(),'missing_binding')
  env.FIREBASE_SERVICE_ACCOUNT_JSON='not json'
  assert.equal(api.fcmConfigurationReason(),'invalid_json')
  env.FIREBASE_SERVICE_ACCOUNT_JSON='null'
  assert.equal(api.fcmConfigurationReason(),'missing_fields')
  env.FIREBASE_SERVICE_ACCOUNT_JSON=JSON.stringify({...account,private_key:123})
  assert.equal(api.fcmConfigurationReason(),'missing_fields')
  env.FIREBASE_SERVICE_ACCOUNT_JSON=JSON.stringify({...account,token_uri:'https://invalid.example/token'})
  assert.equal(api.fcmConfigurationReason(),'unsupported_token_uri')
  env.FIREBASE_SERVICE_ACCOUNT_JSON=JSON.stringify(account)
  env.FIREBASE_PROJECT_ID='wrong'
  assert.equal(api.fcmConfigurationReason(),'project_mismatch')
  env.FIREBASE_PROJECT_ID='fixture'
  assert.equal(api.fcmConfigurationReason(),'ready')
})

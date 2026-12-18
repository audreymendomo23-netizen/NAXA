package cm.naxa.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import org.json.JSONArray

internal data class StockSheet(val name:String,val rows:List<List<Any?>>) {
    fun matrix()=JSONArray(rows.map{JSONArray(it)})
}
/** Parse selected stock data locally, bounded decompression; no XML external resources. */
internal object NativeStockWorkbook {
    private const val MAX_FILE=8*1024*1024
    private const val MAX_ZIP=24*1024*1024
    private fun bounded(input:InputStream,max:Int):ByteArray {
        val output=ByteArrayOutputStream()
        val buf=ByteArray(8192)
        while(true){val n=input.read(buf);if(n<0)break;if(n==0)continue
            require(output.size()+n<=max){"Fichier trop volumineux."};output.write(buf,0,n)}
        return output.toByteArray()
    }
    fun read(input:InputStream):List<StockSheet> {
        val bytes=bounded(input,MAX_FILE)
        require(bytes.isNotEmpty()){"Fichier vide."}
        if(bytes.size>=4&&bytes[0]==80.toByte()&&bytes[1]==75.toByte())return xlsx(bytes)
        require(!(bytes[0]==0xD0.toByte()&&bytes.size>1&&bytes[1]==0xCF.toByte())){"Format XLS ancien : enregistrez en XLSX ou CSV."}
        val text=bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        require(!text.contains('\u0000')&&!text.contains('\uFFFD')){"Ce fichier ne peut pas être lu. Ouvrez-le dans Excel et enregistrez une nouvelle copie en CSV."}
        return listOf(StockSheet("Import",csv(text)))
    }
    internal fun csv(text:String):List<List<Any?>> {
        val samples=text.lineSequence().filter{it.isNotBlank()}.take(10).toList()
        fun count(line:String,separator:Char):Int { var quoted=false;var result=0;for(c in line){if(c=='"')quoted=!quoted else if(!quoted&&c==separator)result++};return result }
        val separator=listOf(';','\t',',').maxByOrNull{c->samples.sumOf{count(it,c)}}?:';'
        val result=mutableListOf<List<Any?>>();val row=mutableListOf<Any?>();val field=StringBuilder()
        var quoted=false;var i=0
        fun cell(){require(field.length<=512&&row.size<80){"Cellule ou colonne trop grande."};row.add(field.toString());field.setLength(0)}
        fun line(){cell();if(row.any{it.toString().isNotBlank()}){require(result.size<5001){"Plus de 5000 lignes."};result.add(row.toList())};row.clear()}
        while(i<text.length){val c=text[i]
            when{
                c=='"'&&quoted&&i+1<text.length&&text[i+1]=='"'->{field.append('"');i++}
                c=='"'->quoted=!quoted
                c==separator&&!quoted->cell()
                (c=='\n'||c=='\r')&&!quoted->{if(c=='\r'&&i+1<text.length&&text[i+1]=='\n')i++;line()}
                else->field.append(c)
            };require(field.length<=512){"Cellule trop longue."};i++
        }
        require(!quoted){"Le fichier CSV contient une cellule incomplète. Vérifiez le fichier, puis enregistrez une nouvelle copie."}
        if(field.isNotEmpty()||row.isNotEmpty())line()
        require(result.size>=2){"Aucune donnée importable."};return result
    }
    private fun xml(bytes:ByteArray,handler:DefaultHandler) {
        val source=bytes.toString(Charsets.UTF_8)
        require(bytes.none{it==0.toByte()}&&!source.contains('\uFFFD')&&!source.contains("<!DOCTYPE",ignoreCase=true)){"XML non autorisé."}
        val reader=SAXParserFactory.newInstance().apply{isNamespaceAware=true}.newSAXParser().xmlReader
        runCatching{reader.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true)}
        runCatching{reader.setFeature("http://xml.org/sax/features/external-general-entities",false)}
        runCatching{reader.setFeature("http://xml.org/sax/features/external-parameter-entities",false)}
        reader.entityResolver=org.xml.sax.EntityResolver{_,_->throw SAXException("Ressource externe interdite")}
        reader.contentHandler=handler;reader.parse(InputSource(ByteArrayInputStream(bytes)))
    }
    private fun tag(local:String,q:String)=local.ifEmpty{q.substringAfter(':')}
    private fun attr(a:Attributes,name:String):String?=(0 until a.length).firstOrNull{a.getLocalName(it)==name||a.getQName(it).substringAfter(':')==name}?.let{a.getValue(it)}
    private fun xlsx(bytes:ByteArray):List<StockSheet>{
        val files=mutableMapOf<String,ByteArray>();var total=0;var entries=0
        ZipInputStream(ByteArrayInputStream(bytes)).use{zip->
            while(true){val e=zip.nextEntry?:break
                require(++entries<=512){"Classeur trop complexe."}
                if(!e.isDirectory){
                    val b=bounded(zip,MAX_ZIP-total);total+=b.size
                    require(!files.containsKey(e.name)){"Classeur ambigu."}
                    files[e.name]=b
                };zip.closeEntry()
            }
        }
        val book=files["xl/workbook.xml"]?:error("Classeur XLSX invalide.")
        val rel=files["xl/_rels/workbook.xml.rels"]?:error("Aucune feuille ne peut être lue dans ce classeur.")
        val targets=mutableMapOf<String,String>();val sheets=mutableListOf<Pair<String,String>>()
        var date1904=false
        xml(book,object:DefaultHandler(){
            override fun startElement(uri:String,local:String,q:String,a:Attributes){
                when(tag(local,q)){
                    "sheet"->{val id=attr(a,"id");val name=attr(a,"name");if(id!=null&&name!=null)sheets.add(name to id)}
                    "workbookPr"->date1904=attr(a,"date1904") in setOf("1","true")
                }
            }
        })
        require(!date1904){"Les dates de ce classeur ne peuvent pas être lues. Enregistrez une nouvelle copie en CSV."}
        xml(rel,object:DefaultHandler(){
            override fun startElement(uri:String,local:String,q:String,a:Attributes){
                if(tag(local,q)=="Relationship"&&attr(a,"Type").orEmpty().endsWith("/worksheet")){
                    val id=attr(a,"Id")?:return;val raw=attr(a,"Target")?:return
                    require(attr(a,"TargetMode")!="External"&&!raw.contains("..")&&!raw.contains(':')){"Feuille externe interdite."}
                    targets[id]=if(raw.startsWith("/"))raw.trimStart('/') else "xl/"+raw
                }
            }
        })
        val shared=mutableListOf<String>()
        files["xl/sharedStrings.xml"]?.let{b->xml(b,object:DefaultHandler(){
            var inText=false;val value=StringBuilder()
            override fun startElement(uri:String,local:String,q:String,a:Attributes){when(tag(local,q)){"si"->value.setLength(0);"t"->inText=true}}
            override fun characters(ch:CharArray,start:Int,length:Int){if(inText){value.append(ch,start,length);require(value.length<=512){"Cellule trop longue."}}}
            override fun endElement(uri:String,local:String,q:String){when(tag(local,q)){"t"->inText=false;"si"->{require(shared.size<400000);shared.add(value.toString())}}}
        })}
        require(sheets.size in 1..30){"Nombre de feuilles invalide."}
        return sheets.mapNotNull{(name,id)->
            val data=files[targets[id]]?:return@mapNotNull null
            val matrix=mutableListOf<List<Any?>>()
            xml(data,object:DefaultHandler(){
                val row=mutableListOf<Any?>();var col=0;var type="";var capture=false;var formula=false;val value=StringBuilder()
                override fun startElement(uri:String,local:String,q:String,a:Attributes){
                    when(tag(local,q)){
                        "row"->row.clear()
                        "c"->{val ref=attr(a,"r").orEmpty();val letters=ref.takeWhile{it in 'A'..'Z'}
                            col=if(letters.isBlank())row.size else letters.fold(0){n,c->n*26+(c-'A')+1}-1
                            require(col in 0..79){"Plus de 80 colonnes."};type=attr(a,"t").orEmpty();formula=false;value.setLength(0)}
                        "f"->formula=true
                        "v","t"->capture=true
                    }
                }
                override fun characters(ch:CharArray,start:Int,length:Int){if(capture){value.append(ch,start,length);require(value.length<=512){"Cellule trop longue."}}}
                override fun endElement(uri:String,local:String,q:String){
                    when(tag(local,q)){
                        "v","t"->capture=false
                        "c"->{val v=value.toString()
                            require(!formula||v.isNotBlank()){"Formule sans résultat enregistré."}
                            val parsed:Any?=when(type){
                                "s"->shared.getOrNull(v.toIntOrNull()?:-1)?:error("Une cellule du classeur ne peut pas être lue. Vérifiez le fichier.")
                                "inlineStr","str","d"->v
                                "b"->if(v=="1")"true" else "false"
                                "e"->error("Cellule Excel en erreur.")
                                else->v.toLongOrNull()?:v.toDoubleOrNull()?.takeIf{it.isFinite()}?:v
                            }
                            while(row.size<=col)row.add(null);row[col]=parsed
                        }
                        "row"->{if(row.any{it!=null&&it.toString().isNotBlank()}){require(matrix.size<5001){"Plus de 5000 lignes."};matrix.add(row.toList())}}
                    }
                }
            })
            if(matrix.size>=2)StockSheet(name,matrix) else null
        }.also{require(it.isNotEmpty()){"Aucune feuille importable."}}
    }
}

package cm.naxa.app
import org.junit.Assert.*
import org.junit.Test
class NativeStockWorkbookTest {
    @Test fun semicolonAndQuotedFields(){
        val rows=NativeStockWorkbook.csv("Nom;Quantité\n\"Produit; A\";12\nB;2")
        assertEquals("Produit; A",rows[1][0]);assertEquals("12",rows[1][1]);assertEquals(3,rows.size)
    }
    @Test fun rejectsUnclosedQuote(){assertThrows(IllegalArgumentException::class.java){NativeStockWorkbook.csv("Nom;Quantité\n\"Produit;12")}}
    @Test fun rejectsMoreThan80Columns(){assertThrows(IllegalArgumentException::class.java){NativeStockWorkbook.csv((1..81).joinToString(";")+"\nA;1")}}
    @Test fun csvWithMetadataAndComma(){val rows=NativeStockWorkbook.csv("Inventaire\nNom,Quantité\n\"Produit, A\",12");assertEquals(listOf("Produit, A","12"),rows[2])}
    private fun workbook(unsafe:Boolean=false):java.io.ByteArrayInputStream {
        val out=java.io.ByteArrayOutputStream()
        val book=if(unsafe) "<!DOCTYPE workbook [<!ENTITY e SYSTEM 'file:///never-read'>]><workbook>&e;</workbook>" else """<workbook xmlns:r="urn:r"><sheets><sheet name="A" r:id="r1"/><sheet name="B" r:id="r2"/></sheets></workbook>"""
        val rel="""<Relationships><Relationship Id="r1" Type="x/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="r2" Type="x/worksheet" Target="worksheets/sheet2.xml"/></Relationships>"""
        val shared="""<sst><si><t>Nom</t></si><si><r><t>Produit</t></r><r><t> A</t></r></si></sst>"""
        val sheet="""<worksheet><sheetData><row><c r="A1" t="s"><v>0</v></c><c r="B1" t="inlineStr"><is><t>Quantité</t></is></c></row><row><c r="A2" t="s"><v>1</v></c><c r="B2"><v>12</v></c></row></sheetData></worksheet>"""
        java.util.zip.ZipOutputStream(out).use{zip->
            mapOf("xl/workbook.xml" to book,"xl/_rels/workbook.xml.rels" to rel,"xl/sharedStrings.xml" to shared,"xl/worksheets/sheet1.xml" to sheet,"xl/worksheets/sheet2.xml" to sheet).forEach{(name,value)->zip.putNextEntry(java.util.zip.ZipEntry(name));zip.write(value.toByteArray());zip.closeEntry()}
        }
        return java.io.ByteArrayInputStream(out.toByteArray())
    }
    @Test fun xlsxMultipleSheetsAndSharedStrings(){
        val sheets=NativeStockWorkbook.read(workbook());assertEquals(listOf("A","B"),sheets.map{it.name});assertEquals("Produit A",sheets[0].rows[1][0]);assertEquals(12L,sheets[0].rows[1][1])
    }
    @Test fun xlsxRejectsDoctype(){assertThrows(IllegalArgumentException::class.java){NativeStockWorkbook.read(workbook(true))}}
}

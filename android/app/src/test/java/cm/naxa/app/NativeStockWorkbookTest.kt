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
}

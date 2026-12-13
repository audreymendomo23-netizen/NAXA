package cm.naxa.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.print.PageRange
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35])
class TicketRendersTest {
    @Test fun generatesOnlyTheRequestedSheets() {
        val bitmap=Bitmap.createBitmap(124,124,Bitmap.Config.ARGB_8888)
        val ticket=ClientTicket("Test",List(61) { "Ligne" to it.toString() },"Test")
        val printer=ClientTicketPrint(ticket,bitmap)
        bitmap.eraseColor(Color.BLACK)
        val dir=File(System.getProperty("proofDir"),"ticket").apply { mkdirs() }
        fun render(range:PageRange):List<Int> {
            val indices=mutableListOf<Int>()
            printer.renderSheets(arrayOf(range),CancellationSignal()) { index,draw ->
                val image=Bitmap.createBitmap(595,842,Bitmap.Config.ARGB_8888)
                image.eraseColor(Color.WHITE)
                draw(Canvas(image))
                assertEquals(Color.BLACK,image.getPixel(90,720))
                assertTrue((48..540).any { x -> (110..125).any { y -> image.getPixel(x,y)!=Color.WHITE } })
                File(dir,"sheet-$index.png").outputStream().use {
                    assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,it))
                }
                image.recycle()
                indices.add(index)
            }
            return indices
        }
        try {
            assertEquals(listOf(0,1,2),render(PageRange.ALL_PAGES))
            assertEquals(listOf(1),render(PageRange(1,1)))
            assertTrue(render(PageRange(3,4)).isEmpty())
            assertThrows(OperationCanceledException::class.java) {
                printer.renderSheets(arrayOf(PageRange.ALL_PAGES),CancellationSignal().apply { cancel() }) { _,_ ->
                    fail("Cancelled job drew a sheet")
                }
            }
        } finally { bitmap.recycle() }
    }
}

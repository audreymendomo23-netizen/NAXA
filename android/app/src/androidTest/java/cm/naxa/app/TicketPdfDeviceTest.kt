package cm.naxa.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

@RunWith(AndroidJUnit4::class)
class TicketPdfDeviceTest {
    @Test fun generatesOnlyTheRequestedSheets() {
        val bitmap=Bitmap.createBitmap(124,124,Bitmap.Config.ARGB_8888)
        val ticket=ClientTicket("Test",List(61) { "Ligne" to it.toString() },"Test")
        val printer=ClientTicketPrint(ticket,bitmap)
        val temp=File.createTempFile("receipt",".pdf",InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        try {
            for((range,count) in listOf(PageRange.ALL_PAGES to 3, PageRange(1,1) to 1)) {
                temp.outputStream().use { printer.writePdf(it,arrayOf(range),CancellationSignal()) }
                PdfRenderer(ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                    assertEquals(count,pdf.pageCount)
                    pdf.openPage(0).use { page -> assertEquals(595,page.width); assertEquals(842,page.height) }
                }
            }
        } finally { temp.delete(); bitmap.recycle() }
    }
}

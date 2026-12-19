package cm.naxa.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class NativeStockServicePaginationTest {
    private fun ids(n:Int)= (1..n).map { "00000000-0000-4000-8000-"+it.toString().padStart(12,'0') }

    @Test fun readsPastOneHundredEvenWithShortTransportPages() { runBlocking {
        val source=ids(247);val cursors=mutableListOf<String?>()
        val actual=StockServicePagination.all(fetch={cursor->
            cursors.add(cursor)
            source.filter {cursor==null || it>cursor}.take(43)
        },id={it})
        assertEquals(source,actual)
        assertEquals(source.last(),cursors.last())
        val complete=source.associateWith {0}
        assertTrue(StockServicePagination.complete(source.toSet(),complete))
        assertFalse(StockServicePagination.complete(source.toSet(),complete-source[101]))
        assertFalse(StockServicePagination.complete(source.toSet(),complete+(ids(248).last() to 0)))
    } }

    @Test fun rejectsDuplicateCursorInsteadOfClosingOnAnIncompleteList() { runBlocking {
        val key=ids(1).single()
        assertTrue(runCatching {
            StockServicePagination.all(fetch={listOf(key)},id={it})
        }.exceptionOrNull() is IllegalArgumentException)
    } }

    @Test fun respectsServerFiveThousandLineLimit() { runBlocking {
        val max=ids(5000);val plus=ids(5001)
        suspend fun read(values:List<String>):List<String> = StockServicePagination.all(fetch={cursor ->
            values.filter{cursor==null || it>cursor}.take(StockServicePagination.PAGE_SIZE)
        },id={it})
        assertEquals(max,read(max))
        assertTrue(runCatching{read(plus)}.exceptionOrNull() is StockServiceContractLimit)
        assertFalse(StockServicePagination.complete(plus.toSet(),plus.associateWith{0}))
    } }
}

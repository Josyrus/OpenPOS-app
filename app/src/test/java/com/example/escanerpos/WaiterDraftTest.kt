package com.example.escanerpos

import com.example.escanerpos.domain.waiter.MenuItem
import com.example.escanerpos.domain.waiter.OrderDraft
import org.junit.Assert.assertEquals
import org.junit.Test

class WaiterDraftTest {
    private val taco = MenuItem("750222", "Taco", 25.0, "", null)

    @Test fun addsSeveralAtOnceUpTo99() {
        var draft = OrderDraft.add(emptyList(), taco, 3)
        assertEquals(3, draft.single().qty)
        draft = OrderDraft.add(draft, taco, 98) // el POS rechaza más de 99 en un renglón
        assertEquals(99, draft.single().qty)
        assertEquals(99, OrderDraft.add(emptyList(), taco, 150).single().qty)
    }
}

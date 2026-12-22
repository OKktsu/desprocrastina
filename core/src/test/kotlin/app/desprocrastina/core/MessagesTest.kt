package app.desprocrastina.core

import kotlin.test.Test
import kotlin.test.assertNotEquals

class MessagesTest {
    @Test fun `nunca repete a frase anterior`() {
        var last = nextMessage()
        repeat(200) {
            val next = nextMessage(last)
            assertNotEquals(last, next)
            last = next
        }
    }
}

package com.miflix.native2.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LiteNativeBoundaryRP328Test {
    @Test fun noNativeSearchOrAccountValidation() = runBlocking {
        val repo=NativeSourceRepository()
        val rows=repo.search("local","test",listOf("Example"),"series","2020",1,1,Long.MAX_VALUE)
        assertTrue(rows.isEmpty())
        assertTrue(runCatching {repo.validate("test")}.isFailure)
    }
}

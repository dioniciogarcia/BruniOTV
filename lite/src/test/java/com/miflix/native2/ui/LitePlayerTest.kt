package com.miflix.native2.ui

import org.junit.Assert.*
import org.junit.Test

class LitePlayerTest {
    @Test fun audioLanguagesReadAsPlainSpanish() {
        assertEquals("Español latino",LiteAudioNames.language("es-419",null))
        assertEquals("Español latino",LiteAudioNames.language("la",""))
        assertEquals("Español de España",LiteAudioNames.language("es-ES",null))
        assertEquals("Inglés",LiteAudioNames.language("en",null))
        assertEquals("Francés",LiteAudioNames.language("fr",null))
        assertEquals("Idioma sin identificar",LiteAudioNames.language("und",null))
    }
    @Test fun episodeLineIsSpelledOut() {
        assertEquals("Temporada 1 · Episodio 2 · Tripas",LitePlayer.episode(1,2,"Tripas"))
        assertEquals("Temporada 1 · Episodio 2",LitePlayer.episode(1,2," "))
    }
    @Test fun subtitlesMoveAboveTheControls() {
        assertTrue(LitePlayer.subtitleSpace(true,false)>LitePlayer.subtitleSpace(true,true))
        assertTrue(LitePlayer.subtitleSpace(true,true)>LitePlayer.subtitleSpace(false,false))
    }
}
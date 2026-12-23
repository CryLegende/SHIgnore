package org.Cry_Legende.sHIgnore;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CibleTest {

    private static final List<String> CONNECTES = List.of("Maxence", "Maxime", "Zoe");

    private static String viser(String nom, String connecte, String dejaVenu) {
        return Ecouteurs.viser(nom, connecte, dejaVenu, CONNECTES, j -> j);
    }

    @Test
    void lePseudoExactPasseDAbord() {
        assertEquals("Zoe", viser("zoe", "Zoe", "autre"));
        assertEquals("Max", viser("max", null, "Max"));
    }

    @Test
    void unDebutDePseudoDesigneLePlusCourtConnecte() {
        assertEquals("Maxime", viser("MAX", null, null));
        assertEquals("Maxence", viser("maxen", null, null));
    }

    @Test
    void unMotQuiNEstPasUnJoueur() {
        assertNull(viser("accept", null, null));
    }
}

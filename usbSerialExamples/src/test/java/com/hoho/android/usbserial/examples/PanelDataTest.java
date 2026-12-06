package com.hoho.android.usbserial.examples;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PanelDataTest {
    @Test
    public void modeUpdatesFromDirectAndSplitKeyValueResponses() {
        PanelData panelData = new PanelData();
        List<String> observedModes = new ArrayList<>();
        Runnable onParsed = () -> observedModes.add(panelData.getPanelString("mode"));

        panelData.parse("{mode:bANR}".getBytes(StandardCharsets.UTF_8), onParsed);
        panelData.parse("{KEY:mo".getBytes(StandardCharsets.UTF_8), onParsed);
        panelData.parse("de}{VALUE:bMI".getBytes(StandardCharsets.UTF_8), onParsed);
        panelData.parse("CRO}".getBytes(StandardCharsets.UTF_8), onParsed);
        panelData.parse("{mode:bDRIP}".getBytes(StandardCharsets.UTF_8), onParsed);

        assertEquals(Arrays.asList("bANR", "bMICRO", "bDRIP"), observedModes);
        assertEquals("bDRIP", panelData.getPanelString("mode"));
    }

    @Test
    public void nrResponseSelectsNrButton() {
        PanelData panelData = new PanelData();
        panelData.parse("{mode:bNR}".getBytes(StandardCharsets.UTF_8), () -> {});
        assertEquals(R.id.bbnr, TerminalFragment.modeButtonId(panelData.getPanelString("mode")));
        assertEquals(R.id.bbnr, TerminalFragment.modeButtonId("bBNR"));
        assertEquals(-1, TerminalFragment.modeButtonId(null));
        assertEquals(-1, TerminalFragment.modeButtonId("unknown"));
    }
}

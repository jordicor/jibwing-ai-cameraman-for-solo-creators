package com.acerting.jibwing;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class AiPreferencesTest {
    private static AiPreferences.Review review(String text){return new AiPreferences.Review(text, "");}

    @Test public void everyLanguageHasACodeAndItsOwnNameAndChineseIsLeftOut() {
        assertEquals(AiPreferences.CODES.length,AiPreferences.NATIVE.length);
        Set<String> codes=new HashSet<>(Set.of(AiPreferences.CODES));
        assertEquals(AiPreferences.CODES.length,codes.size());
        for(String code:AiPreferences.CODES)assertFalse(code,code.startsWith("zh"));
        assertFalse(codes.contains(AiPreferences.AUTO));
    }

    @Test public void savedTextWaitsForItsCheckAndOnlyItsOwnVerdictCounts() {
        MemoryPreferences saved=new MemoryPreferences();
        AiPreferences ai=new AiPreferences(saved),screen=new AiPreferences(saved);
        assertFalse(ai.needsCheck());
        // Unicode spaces around it go, as the server strips them.
        assertTrue(ai.custom(" Call me Sam."+(char)0xA0+(char)0x3000));
        assertEquals("Call me Sam.",ai.custom());
        assertFalse(ai.custom("Call me Sam."));
        assertEquals(AiPreferences.Status.UNCHECKED,screen.status());
        assertTrue(ai.needsCheck());
        ai.checking(review("Call me Sam."));
        assertEquals(AiPreferences.Status.CHECKING,screen.status());
        // A check running is not asked for again.
        assertFalse(screen.needsCheck());
        // A connection that closes before the answer leaves the text for the next one.
        ai.stopChecking(review("Call me Sam."));
        assertEquals(AiPreferences.Status.UNCHECKED,screen.status());
        assertTrue(ai.needsCheck());
        ai.checking(review("Call me Sam."));
        assertTrue(ai.verdict(review("Call me Sam."),true,""));
        assertEquals(AiPreferences.Status.ACCEPTED,screen.status());
        assertFalse(ai.needsCheck());
        assertFalse(ai.verdict(review("Call me Sam."),true,""));
        // A verdict on a text the person changed since changes nothing.
        assertTrue(screen.custom("Be a pirate."));
        assertFalse(ai.verdict(review("Call me Sam."),false,"No."));
        assertEquals(AiPreferences.Status.UNCHECKED,ai.status());
        assertTrue(ai.failed(review("Be a pirate."),"The review gave no verdict in time"));
        assertEquals(AiPreferences.Status.UNCHECKED,screen.status());
        assertEquals("The review gave no verdict in time",screen.reason());
        assertTrue(ai.needsCheck());
        assertTrue(ai.verdict(review("Be a pirate."),false,"Not allowed."));
        assertEquals(AiPreferences.Status.REJECTED,screen.status());
        assertEquals("Not allowed.",screen.reason());
        // A new text starts unchecked, without the old reason.
        assertTrue(screen.custom("Be a ninja."));
        assertEquals("",ai.reason());
        assertTrue(screen.custom("   "));
        assertFalse(ai.needsCheck());
        assertThrows(IllegalArgumentException.class,()->ai.custom("x".repeat(AiPreferences.MAX_CUSTOM_CHARS+1)));
        assertThrows(IllegalArgumentException.class,()->ai.language("zh"));
        ai.language("ja");
        assertEquals("ja",screen.language());
    }

    @Test public void aCheckOfAnOldTextNeverHoldsTheNewOneAndAFailureKeepsAVerdict() {
        MemoryPreferences saved=new MemoryPreferences();
        AiPreferences ai=new AiPreferences(saved);
        ai.custom("Call me Sam.");ai.checking(review("Call me Sam."));
        // Cleared while its check runs: the same text saved again waits for a check of its own.
        ai.custom("");
        assertFalse(ai.verdict(review("Call me Sam."),true,""));
        ai.custom("Call me Sam.");
        assertEquals(AiPreferences.Status.UNCHECKED,ai.status());
        assertTrue(ai.needsCheck());
        // Two checks of one text: the one that fails after the other's verdict changes nothing.
        ai.checking(review("Call me Sam."));
        assertTrue(ai.verdict(review("Call me Sam."),true,""));
        assertFalse(ai.failed(review("Call me Sam."),"The review gave no verdict in time"));
        assertEquals(AiPreferences.Status.ACCEPTED,ai.status());
        assertEquals("",ai.reason());
    }

    @Test public void changingServerOrBrainDiscardsOldVerdictsAndLateReplies() {
        MemoryPreferences saved=new MemoryPreferences();
        AiPreferences ai=new AiPreferences(saved),screen=new AiPreferences(saved);
        ai.custom("Call me Sam.");ai.language("es-ES");ai.context("wss://first.example/session","gemini:live");
        AiPreferences.Review first=ai.review();
        assertTrue(ai.verdict(first,true,""));
        assertEquals(AiPreferences.Status.ACCEPTED,screen.status());

        screen.context("wss://first.example/session","xai:live");
        assertTrue(ai.needsCheck());assertEquals("Call me Sam.",ai.custom());assertEquals("es-ES",ai.language());
        AiPreferences.Review second=ai.review();ai.checking(second);
        assertFalse(ai.verdict(first,false,"Old rejection"));
        assertFalse(ai.failed(first,"Old failure"));ai.stopChecking(first);
        assertEquals(AiPreferences.Status.CHECKING,screen.status());
        assertTrue(ai.failed(second,"No reviewer for this brain"));
        assertEquals(AiPreferences.Status.UNCHECKED,screen.status());
        assertEquals("No reviewer for this brain",screen.reason());

        assertTrue(ai.verdict(second,false,"Rejected here"));
        screen.context("wss://second.example/session","xai:live");
        assertTrue(ai.needsCheck());assertEquals("",screen.reason());
        assertFalse(ai.verdict(second,true,""));
        assertTrue(ai.verdict(ai.review(),true,""));
        screen.context("wss://second.example/session","xai:live");
        assertEquals(AiPreferences.Status.ACCEPTED,screen.status());
    }

    @Test public void labelsShowTheOwnNameThenTheScreensNameForItOnce() {
        Locale english=Locale.ENGLISH,spanish=Locale.forLanguageTag("es"),japanese=Locale.JAPANESE;
        assertEquals("Deutsch · German",AiPreferences.label(AiPreferences.index("de"),english));
        assertEquals("English (UK)",AiPreferences.label(AiPreferences.index("en-GB"),english));
        assertEquals("Español (España) · Spanish (Spain)",AiPreferences.label("es-ES","Match how I speak",english));
        assertEquals("Español (España)",AiPreferences.label("es-ES","Según el idioma en que le hable",spanish));
        assertEquals("Deutsch · Alemán",AiPreferences.label(AiPreferences.index("de"),spanish));
        assertEquals("Italiano",AiPreferences.label(AiPreferences.index("it"),spanish));
        assertEquals("Deutsch · ドイツ語",AiPreferences.label(AiPreferences.index("de"),japanese));
        assertEquals("Match how I speak",AiPreferences.label(AiPreferences.AUTO,"Match how I speak",english));
        assertEquals(-1,AiPreferences.index("zh"));
        assertThrows(IllegalArgumentException.class,()->AiPreferences.label("xx","Match how I speak",english));
    }
}

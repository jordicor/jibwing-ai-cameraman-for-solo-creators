package com.acerting.jibwing;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

/** What the AI speaks and the person's custom instructions, kept on this phone and sent when a conversation starts.
 *  The language codes are the server's (opticnerve/spoken_languages.py), shown by their own name, then in the screen's language.
 *  Custom instructions carry the server's verdict on them: the server checks each text once, when it is saved while
 *  connected, at the next connection, or at the latest when a conversation starts. */
final class AiPreferences {
    static final String AUTO="auto";
    /** The server refuses longer custom instructions (opticnerve/companion/preferences.py). */
    static final int MAX_CUSTOM_CHARS=1500;
    /** Not checked yet, being checked, or the server's verdict. */
    enum Status{UNCHECKED,CHECKING,ACCEPTED,REJECTED}
    static final String[] CODES={"en-US","en-GB","es-ES","es-419","pt-BR","pt-PT","fr","de","it","nl","pl","sv","da","no","fi",
        "cs","sk","ro","hu","el","bg","hr","uk","ru","tr","ar","hi","ta","id","ms","fil","vi","ja","ko"};
    static final String[] NATIVE={"English (US)","English (UK)","Español (España)","Español (Latinoamérica)","Português (Brasil)",
        "Português (Portugal)","Français","Deutsch","Italiano","Nederlands","Polski","Svenska","Dansk","Norsk","Suomi","Čeština",
        "Slovenčina","Română","Magyar","Ελληνικά","Български","Hrvatski","Українська","Русский","Türkçe","العربية","हिन्दी",
        "தமிழ்","Bahasa Indonesia","Bahasa Melayu","Filipino","Tiếng Việt","日本語","한국어"};
    private static final String FILE="ai",LANGUAGE="language",CUSTOM="custom_instructions",STATUS="custom_status",REASON="custom_reason";

    /** The screen and the server connection read and change these settings from different threads. */
    private static final Object LOCK=new Object();
    /** The text this app is having checked now. Never saved: a check cut short by a lost connection or by the end of
     *  the app leaves the text unchecked, and the next connection checks it. */
    private static String checking;

    private final SharedPreferences saved;
    AiPreferences(Context context){this(context.getSharedPreferences(FILE,Context.MODE_PRIVATE));}
    AiPreferences(SharedPreferences saved){this.saved=saved;}

    String language(){synchronized(LOCK){return saved.getString(LANGUAGE,AUTO);}}
    void language(String code) {
        if(!AUTO.equals(code)&&index(code)<0)throw new IllegalArgumentException("Unknown AI language "+code);
        synchronized(LOCK){saved.edit().putString(LANGUAGE,code).apply();}
    }
    String custom(){synchronized(LOCK){return saved.getString(CUSTOM,"");}}
    Status status() {
        synchronized(LOCK) {
            Status kept=Status.valueOf(saved.getString(STATUS,Status.UNCHECKED.name()));
            String text=custom();
            return kept==Status.UNCHECKED&&!text.isEmpty()&&text.equals(checking)?Status.CHECKING:kept;
        }
    }
    /** Why the server did not accept them, or why the last check failed; empty otherwise. */
    String reason(){synchronized(LOCK){return saved.getString(REASON,"");}}
    /** New text is unchecked until the server says otherwise; false when it is the text already saved. */
    boolean custom(String text) {
        String value=trimmed(text);
        if(value.length()>MAX_CUSTOM_CHARS)throw new IllegalArgumentException("Custom instructions take at most "+MAX_CUSTOM_CHARS+" characters");
        synchronized(LOCK) {
            if(value.equals(custom()))return false;
            // A check of the old text may still answer; this text gets its own check.
            checking=null;
            saved.edit().putString(CUSTOM,value).putString(STATUS,Status.UNCHECKED.name()).putString(REASON,"").apply();
            return true;
        }
    }
    /** Whether the saved text waits for a check that is not running. */
    boolean needsCheck(){synchronized(LOCK){return !custom().isEmpty()&&status()==Status.UNCHECKED;}}
    void checking(String text){synchronized(LOCK){if(text.equals(custom()))checking=text;}}
    /** The connection that was checking {@code text} closed before an answer. */
    void stopChecking(String text){synchronized(LOCK){if(text.equals(checking))checking=null;}}
    /** The server's verdict on {@code text}: whether it changed what the screen shows (false when the person changed
     *  the text since, or the verdict was known already). */
    boolean verdict(String text,boolean accepted,String reason) {
        synchronized(LOCK) {
            stopChecking(text);
            if(!text.equals(custom()))return false;
            Status now=accepted?Status.ACCEPTED:Status.REJECTED;String why=accepted?"":reason;
            if(saved.getString(STATUS,"").equals(now.name())&&reason().equals(why))return false;
            saved.edit().putString(STATUS,now.name()).putString(REASON,why).apply();
            return true;
        }
    }
    /** The check of {@code text} did not finish: it stays unchecked, with the error to show. A verdict another check
     *  gave it already stays. */
    boolean failed(String text,String error) {
        synchronized(LOCK) {
            stopChecking(text);
            if(!text.equals(custom())||!saved.getString(STATUS,Status.UNCHECKED.name()).equals(Status.UNCHECKED.name()))return false;
            saved.edit().putString(STATUS,Status.UNCHECKED.name()).putString(REASON,error).apply();
            return true;
        }
    }
    /** Without the spaces around it, Unicode ones too (a no-break space), as the server strips them. */
    static String trimmed(String text) {
        int start=0,end=text.length();
        while(start<end&&blank(text.charAt(start)))start++;
        while(end>start&&blank(text.charAt(end-1)))end--;
        return text.substring(start,end);
    }
    private static boolean blank(char c){return Character.isWhitespace(c)||Character.isSpaceChar(c);}

    static int index(String code) {
        for(int i=0;i<CODES.length;i++)if(CODES[i].equals(code))return i;
        return -1;
    }
    /** The language of the screen's texts, which may not be the phone's: an Italian phone shows them in English. */
    static Locale screen(Context context){return Locale.forLanguageTag(context.getString(R.string.ui_language));}
    /** "Deutsch · German" on an English screen: the language's own name, then its name in the {@code screen}'s
     *  language unless it is that language. */
    static String label(int index,Locale screen) {
        Locale language=Locale.forLanguageTag(CODES[index]);
        if(language.getLanguage().equals(screen.getLanguage()))return NATIVE[index];
        String name=language.getDisplayName(screen);
        name=name.substring(0,1).toUpperCase(screen)+name.substring(1);
        // Italian is "italiano" in Spanish too: the same word is shown once.
        return name.equals(NATIVE[index])?name:NATIVE[index]+" · "+name;
    }
    /** The setting as the screen names it; {@code auto} is the screen's own words ("Match how I speak"). */
    static String label(String code,String auto,Locale screen) {
        if(AUTO.equals(code))return auto;
        int index=index(code);
        if(index<0)throw new IllegalArgumentException("Unknown AI language "+code);
        return label(index,screen);
    }
}

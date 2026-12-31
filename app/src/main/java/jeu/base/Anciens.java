package jeu.base;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.regex.*;

/** Quelques fonctions de Java que les Android d'avant 2023 n'ont pas. */
public final class Anciens {
    public static byte[] tout(InputStream e) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(1024, e.available()));
        byte[] b = new byte[32768];
        for (int n; (n = e.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }
    public static String texte(Path p) throws IOException { return new String(Files.readAllBytes(p), StandardCharsets.UTF_8); }
    public static String remplacer(Matcher m, Function<MatchResult, String> par) {
        StringBuffer s = new StringBuffer();
        while (m.find()) m.appendReplacement(s, Matcher.quoteReplacement(par.apply(m.toMatchResult())));
        return m.appendTail(s).toString();
    }
    /** La même liste, à l'envers. */
    public static <T> List<T> envers(List<T> l) { List<T> r = new ArrayList<>(l); Collections.reverse(r); return r; }
    public static <T> T dernier(List<T> l) { return l.get(l.size() - 1); }
    /** Arrays.compare, pour deux tableaux de même taille. */
    public static int compare(int[] a, int[] b) { for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return Integer.compare(a[i], b[i]); return 0; }
    private Anciens() { }
}

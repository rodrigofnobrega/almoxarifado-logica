package almoxarifado.service;

import java.text.Normalizer;
import java.util.Locale;

/** Busca textual sem acento e sem diferenciar maiúsculas (porta do StringUtil.deaccent da API). */
final class Search {
    //@ private normal_behavior
    private /*@ pure @*/ Search() {
    }

    // Pode lançar: o String.jml do OpenJML não especifica replaceAll (está como FIXME).
    // Locale explícito (o mesmo que toLowerCase() usa): a especificação de toLowerCase() no OpenJML é um programa
    // modelo que gera "internal JML error" na checagem de viabilidade.
    /*@ behavior
      @   ensures \result != null;
      @*/
    static /*@ pure @*/ String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.getDefault()), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** true se a query for vazia ou se todas as suas palavras aparecerem em text. */
    /*@ normal_behavior
      @   requires query == null || isBlank(query);
      @   ensures \result;
      @ also behavior
      @   requires query != null && !isBlank(query);
      @*/
    static /*@ pure @*/ boolean matchesAllTokens(String text, /*@ nullable @*/ String query) {
        if (query == null || isBlank(query)) {
            return true;
        }
        String normalizedText = normalize(text);
        for (String token : normalize(query).trim().split("\\s+")) {
            if (!normalizedText.contains(token)) {
                return false;
            }
        }
        return true;
    }

    // String.isBlank não tem especificação no OpenJML; sem ela o ESC trata a chamada como 'assignable \everything'.
    // Sem a teoria de strings do SMT: com ela, o z3 5.1.0 devolve "unknown" (canceled) ou prova, conforme as classes
    // carregadas junto; com charAt sem essa teoria a prova é estável.
    /*@ normal_behavior
      @   ensures \result <==> (\forall int k; 0 <= k && k < text.length();
      @                                      Character.isWhitespace(text.charAt(k)));
      @*/
    //@ @org.jmlspecs.annotation.Options("--smt-strings=false")
    static /*@ spec_public pure @*/ boolean isBlank(String text) {
        //@ maintaining 0 <= i && i <= text.length();
        //@ maintaining (\forall int k; 0 <= k && k < i; Character.isWhitespace(text.charAt(k)));
        //@ decreasing text.length() - i;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}

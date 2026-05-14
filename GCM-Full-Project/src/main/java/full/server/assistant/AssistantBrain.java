package full.server.assistant;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads assistant/knowledge-base.txt and selects answers by weighted keyword overlap + lexical Jaccard.
 * Adding/editing replies = editing the knowledge file (no Java method per FAQ).
 */
public final class AssistantBrain {

    public record Match(KbArticle article, double score) {}

    private static final String RESOURCE_PATH = "/assistant/knowledge-base.txt";
    private static final double FALLBACK_CHAT_THRESHOLD = 10.25;
    private static final double FALLBACK_TICKET_THRESHOLD = 10.25;

    private static final AssistantBrain INSTANCE;

    static {
        try {
            INSTANCE = new AssistantBrain();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static AssistantBrain instance() {
        return INSTANCE;
    }

    private final List<KbArticle> corpus;
    private final KbArticle globalFallback;

    private AssistantBrain() throws IOException {
        String blob = loadResourceUtf8(resourceStream());
        this.corpus = parseArticles(blob);

        KbArticle fb = null;
        for (KbArticle step : corpus) {
            if (step.fallbackOnly()) {
                fb = step;
                break;
            }
        }
        if (fb == null) {
            throw new IllegalStateException("knowledge-base.txt must declare one chunk with fallback=true");
        }
        this.globalFallback = fb;
    }

    public Match matchChat(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            KbArticle empty = new KbArticle("__empty_prompt__", false, false, 999, List.of(),
                    "Say something — catalog maps, purchases, cancellations, refunds, anything GCM?");
            return new Match(empty, 0);
        }
        return selectBest(raw.trim(), FALLBACK_CHAT_THRESHOLD);
    }

    /** Ticket submissions append an explicit routing line when the corpus marks ticket=true. */
    public Match matchTicket(String rawTrimmed) {
        Match inner = selectBest(rawTrimmed, FALLBACK_TICKET_THRESHOLD);
        KbArticle a = inner.article();
        if (a.ticketForward() && !a.fallbackOnly()) {
            String follow = inner.article().response() + "\n\n"
                    + "We’ve flagged this entry so staff replies appear inside **Your tickets**.";
            KbArticle copy = new KbArticle(
                    a.id(), true, false, a.priority(), a.keywords(), follow);
            return new Match(copy, inner.score());
        }
        return inner;
    }

    private Match selectBest(String rawTrimmed, double threshold) {
        String canonMsg = canon(rawTrimmed.toLowerCase(Locale.ROOT));

        Match best = null;
        for (KbArticle art : corpus) {
            if (art.fallbackOnly()) continue;
            double s = score(canonMsg, art);
            Match cand = new Match(art, s);
            if (better(cand, best)) {
                best = cand;
            }
        }

        if (best == null || best.score() < threshold) {
            return new Match(globalFallback, globalFallback.response().isBlank() ? 0 : FALLBACK_CHAT_THRESHOLD / 4);
        }
        return best;
    }

    private static boolean better(Match cand, Match current) {
        if (current == null) return true;
        if (cand.score() > current.score() + 1e-9) return true;
        return Math.abs(cand.score() - current.score()) < 1e-9 && cand.article().priority() > current.article().priority();
    }

    private static String canon(String s) {
        return s.trim().replaceAll("\\s+", " ");
    }

    private double score(String msgCanonLower, KbArticle a) {
        double keywords = keywordHits(msgCanonLower, a.keywords());
        double overlap = lexicalOverlap(msgCanonLower, blobForTokens(a));
        return keywords + overlap + (a.priority() * 0.012);
    }

    private double keywordHits(String msg, Iterable<String> words) {
        double pts = 0;
        for (String phrase : words) {
            String p = canon(phrase.toLowerCase(Locale.ROOT));
            if (p.isEmpty()) continue;
            if (msg.contains(p)) {
                pts += 13.9 + Math.min(22.0, p.length() * 1.25);
            }
        }
        return pts;
    }

    private static String blobForTokens(KbArticle a) {
        return a.response() + " " + String.join(",", a.keywords()) + " " + a.id().replace('_', ' ');
    }

    private double lexicalOverlap(String msgCanonLower, String blobLower) {
        Set<String> mTok = meaningfulTokens(msgCanonLower);
        if (mTok.isEmpty()) return 0;

        Set<String> aTok = meaningfulTokens(blobLower.toLowerCase(Locale.ROOT));
        if (aTok.isEmpty()) return 0;

        Set<String> inter = new LinkedHashSet<>(mTok);
        inter.retainAll(aTok);

        LinkedHashSet<String> union = new LinkedHashSet<>(mTok);
        union.addAll(aTok);

        double jacc = union.isEmpty() ? 0 : (double) inter.size() / (double) union.size();
        return jacc * 38.6 + Math.min(inter.size(), 12) * 2.85;
    }

    private static Set<String> meaningfulTokens(String lowered) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = TOKEN.matcher(lowered);
        while (m.find()) {
            String t = m.group();
            if (t.length() > 1 && !STOPWORDS.contains(t)) out.add(t);
        }
        return out;
    }

    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");

    /** Common glue words stripped from overlap calculation (cheap stand-in for embeddings). */
    private static final Set<String> STOPWORDS = mkStop();

    private static Set<String> mkStop() {
        Set<String> s = new HashSet<>(List.of(
                "the", "a", "an", "and", "or", "to", "of", "for", "in", "on", "with",
                "i", "me", "my", "we", "you", "your", "it", "its", "is", "are", "be", "was",
                "this", "that", "those", "there", "here", "from", "at", "as", "about", "into",
                "please", "just", "can", "could", "would", "will", "do", "does", "did", "want",
                "need", "like", "more", "very", "how", "what", "when", "where", "why", "tell",
                "tell me", "any", "else", "thing", "things", "way", "ways", "get", "got", "go",
                "going", "use", "using", "useful", "help", "helps", "helping", "make", "makes"));
        /* Hebrew fillers often short — keep lexical tokens >1 char heuristic instead of huge dictionaries */
        return s;
    }

    private List<KbArticle> parseArticles(String text) {
        List<String> lines = new ArrayList<>(text.lines().toList());

        List<KbArticle> out = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            String line = lines.get(i);
            if (line.startsWith("###")) {
                ParsedHeader header = ParsedHeader.of(line.substring(3).trim());

                ++i;
                List<String> kws = new ArrayList<>();
                if (i < lines.size() && lines.get(i).startsWith("Keywords:")) {
                    String ks = lines.get(i).substring("Keywords:".length()).trim();
                    if (!ks.isEmpty()) {
                        for (String piece : ks.split(",")) {
                            String p = piece.trim();
                            if (!p.isEmpty()) kws.add(p);
                        }
                    }
                    ++i;
                }

                while (i < lines.size() && lines.get(i).isBlank()) {
                    ++i;
                }

                StringBuilder body = new StringBuilder();
                while (i < lines.size()) {
                    String ln = lines.get(i);
                    if (ln.startsWith("###")) {
                        break;
                    }
                    if (body.length() > 0) body.append('\n');
                    body.append(ln);
                    ++i;
                }

                String response = body.toString().strip();
                if (!response.isEmpty()) {
                    out.add(new KbArticle(
                            header.id,
                            header.ticketForward,
                            header.fallback,
                            header.priority,
                            kws,
                            response));
                }
                continue;
            }
            ++i;
        }

        return out;
    }

    private static final class ParsedHeader {
        final String id;
        final boolean ticketForward;
        final boolean fallback;
        final int priority;

        private ParsedHeader(String id, boolean ticketForward, boolean fallback, int priority) {
            this.id = id.strip();
            this.ticketForward = ticketForward;
            this.fallback = fallback;
            this.priority = priority;
        }

        static ParsedHeader of(String rest) {
            String[] pipes = splitPipes(rest);
            String tid = pipes[0].strip();
            boolean ticketForward = false;
            boolean fb = false;
            int pri = 60;
            for (int j = 1; j < pipes.length; j++) {
                String field = pipes[j].strip();
                String fl = field.toLowerCase(Locale.ROOT);
                if ("ticket=true".equals(fl)) ticketForward = true;
                else if ("ticket=false".equals(fl)) ticketForward = false;
                else if ("fallback=true".equals(fl)) fb = true;
                else if (fl.startsWith("priority=")) {
                    pri = Integer.parseInt(fl.substring("priority=".length()).trim());
                }
            }
            return new ParsedHeader(tid, ticketForward, fb, pri);
        }

        /** Split '|' respecting balanced quotes (none currently, but placeholders safe). */
        private static String[] splitPipes(String line) {
            return line.split("\\|");
        }
    }

    private static String loadResourceUtf8(InputStream in) throws IOException {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(4096);
            String l;
            while ((l = br.readLine()) != null) sb.append(l).append('\n');
            return sb.toString();
        }
    }

    private static InputStream resourceStream() {
        InputStream in = AssistantBrain.class.getResourceAsStream(RESOURCE_PATH);
        if (in == null) {
            throw new IllegalStateException("Missing classpath resource " + RESOURCE_PATH);
        }
        return in;
    }

}

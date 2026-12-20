package org.lahlou.net.ebankbot.credit;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Le résultat brut d'un ToolCallback MCP est un JSON ([{"text":"..."}] ou une chaîne) : on en extrait le texte. */
final class McpResults {
    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private McpResults() {}

    static String text(String raw) {
        if (raw == null) return "";
        String result = raw.trim();
        for (int i = 0; i < 3; i++) {
            Matcher m = TEXT.matcher(result);
            if (m.find()) {
                StringBuilder sb = new StringBuilder();
                do { sb.append(unescape(m.group(1))); } while (m.find());
                result = sb.toString().trim();
            } else if (result.length() > 1 && result.startsWith("\"") && result.endsWith("\"")) {
                result = unescape(result.substring(1, result.length() - 1)).trim();
            } else {
                break;
            }
        }
        return result;
    }

    private static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }
}

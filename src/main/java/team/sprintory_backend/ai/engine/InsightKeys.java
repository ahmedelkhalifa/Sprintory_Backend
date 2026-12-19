package team.sprintory_backend.ai.engine;

import team.sprintory_backend.ai.models.InsightSubject;
import team.sprintory_backend.ai.models.InsightType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;

public final class InsightKeys {
    private static final Pattern KEY = Pattern.compile("(?:PRIORITY|DELAY_RISK|BOTTLENECK):(?:TASK|PERSON|SPRINT|COLUMN|MILESTONE):[1-9][0-9]{0,18}:[0-9a-f]{64}");
    private InsightKeys() {}

    /** Facts must already be canonical, with sorted unordered collections and stable field order. */
    public static String create(InsightType type, InsightSubject subject, long projectId,
                                String ruleVersion, String canonicalFacts) {
        Objects.requireNonNull(canonicalFacts);
        if (projectId <= 0 || ruleVersion == null || ruleVersion.isBlank()) {
            throw new IllegalArgumentException("Invalid rule identity");
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            String input = projectId + ":" + ruleVersion.length() + ":" + ruleVersion + ":" + canonicalFacts;
            String hash = HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
            return type + ":" + subject.type() + ":" + subject.id() + ":" + hash;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean valid(String key) {
        if (key == null || key.length() > 128 || !KEY.matcher(key).matches()) return false;
        try {
            Long.parseLong(key.split(":", 4)[2]);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}

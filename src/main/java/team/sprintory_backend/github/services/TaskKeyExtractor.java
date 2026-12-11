package team.sprintory_backend.github.services;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds task keys such as {@code SPR-12} in GitHub text: branch names, commit messages, pull
 * request titles and descriptions (R28, docs/integrations-docs.md §4.3). Pure, no Spring.
 *
 * <p>A key is a project key (a letter, then 1–9 letters or digits, as {@code CreateProjectRequest}
 * allows), a hyphen and a number, case-insensitive. It must not be glued to other letters or
 * digits: {@code XSPR-12} and {@code SPR-123} do not contain {@code SPR-12}, while
 * {@code feature/spr-15-search} contains {@code SPR-15}.
 */
public final class TaskKeyExtractor {

    private static final Pattern KEY =
            Pattern.compile("(?<![A-Za-z0-9])([A-Za-z][A-Za-z0-9]{1,9})-([0-9]{1,9})(?![A-Za-z0-9])");

    private TaskKeyExtractor() {
    }

    /**
     * The task numbers that the texts mention for this project, in order of first appearance and
     * each once. Keys of other projects are left out; null texts are skipped. Whether a task with
     * that number exists is for the caller to check.
     *
     * @param projectKey the project's key as stored (upper case)
     */
    public static Set<Integer> taskNumbers(String projectKey, String... texts) {
        Set<Integer> numbers = new LinkedHashSet<>();
        for (String text : texts) {
            if (text == null) {
                continue;
            }
            Matcher matcher = KEY.matcher(text);
            while (matcher.find()) {
                if (matcher.group(1).toUpperCase(Locale.ROOT).equals(projectKey)) {
                    numbers.add(Integer.parseInt(matcher.group(2)));
                }
            }
        }
        return numbers;
    }
}

package team.sprintory_backend.github.services;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Key detection (docs/integrations-docs.md §4.3). */
class TaskKeyExtractorTest {

    @Test
    void findsKeysInBranchNamesCommitMessagesAndPullRequestTexts() {
        assertEquals(Set.of(12), TaskKeyExtractor.taskNumbers("SPR", "feature/SPR-12-login-page"));
        assertEquals(Set.of(12, 14), TaskKeyExtractor.taskNumbers("SPR", "Fix SPR-12 and SPR-14\n\nAlso SPR-12"));
        assertEquals(Set.of(3, 7), TaskKeyExtractor.taskNumbers("SPR", "SPR-3 login", null, "Closes (SPR-7)."));
    }

    @Test
    void ignoresLetterCase() {
        assertEquals(Set.of(12), TaskKeyExtractor.taskNumbers("SPR", "fix/spr-12"));
    }

    @Test
    void ignoresOtherProjectsKeysAndKeysInsideLongerWords() {
        assertEquals(Set.of(), TaskKeyExtractor.taskNumbers("SPR", "MOB-12 and XSPR-3 and SPR-4x"));
    }
}

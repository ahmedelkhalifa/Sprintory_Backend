package team.sprintory_backend.attachment.dto;

import org.springframework.data.domain.Sort;
import team.sprintory_backend.exceptionHandler.BadRequestException;

import java.util.Locale;

/**
 * The {@code ?order=} of the Files tab (docs/project-files-docs.md §3.1). Every order ends with
 * the id, so pages never overlap.
 */
public enum ProjectFileOrder {
    /** The default: the latest upload first. */
    NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
    /** A–Z, ignoring case. */
    NAME(Sort.by(Sort.Order.asc("fileName").ignoreCase(), Sort.Order.asc("id"))),
    /** The largest first. */
    SIZE(Sort.by(Sort.Order.desc("sizeBytes"), Sort.Order.desc("id")));

    private final Sort sort;

    ProjectFileOrder(Sort sort) {
        this.sort = sort;
    }

    public Sort sort() {
        return sort;
    }

    /** Null or blank means {@link #NEWEST}; matching ignores case. Anything else is a 400. */
    public static ProjectFileOrder fromQuery(String value) {
        if (value == null || value.isBlank()) {
            return NEWEST;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid 'order': use newest, name or size.");
        }
    }
}

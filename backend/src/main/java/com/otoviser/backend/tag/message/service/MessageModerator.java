package com.otoviser.backend.tag.message.service;

import com.otoviser.backend.tag.TagProperties;
import com.otoviser.backend.common.exception.ApiException;
import com.otoviser.backend.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Rejects visitor texts that contain links or words from the configured block list. */
@Component
public class MessageModerator {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final Pattern LINK = Pattern.compile(
            "(https?://|www\\.|\\b[\\p{L}\\d-]+\\.(com|net|org|io|me|ly|link|xyz|info|biz|tr)\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final Set<String> blockedWords;

    public MessageModerator(TagProperties properties) {
        this.blockedWords = properties.moderation().blockedWords() == null ? Set.of()
                : properties.moderation().blockedWords().stream()
                .map(word -> word.toLowerCase(TURKISH))
                .collect(Collectors.toUnmodifiableSet());
    }

    public void check(String... texts) {
        boolean rejected = Arrays.stream(texts)
                .filter(Objects::nonNull)
                .anyMatch(text -> LINK.matcher(text).find() || containsBlockedWord(text));
        if (rejected) {
            throw new ApiException(ErrorCode.MESSAGE_REJECTED);
        }
    }

    private boolean containsBlockedWord(String text) {
        return WORD_SEPARATOR.splitAsStream(text.toLowerCase(TURKISH)).anyMatch(blockedWords::contains);
    }
}

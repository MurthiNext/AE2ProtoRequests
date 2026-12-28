package com.murthinext.ae2pr.item.proto_terminal.story.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.FriendlyByteBuf;

public record StoryDigest(String bundleDigest, Map<String, String> languageDigests) {

    public static final StoryDigest INVALID = new StoryDigest("invalid", Map.of());
    static final int MAX_LANGUAGES = 64;
    private static final int MAX_DIGEST_LENGTH = 64;

    public StoryDigest {
        bundleDigest = bundleDigest == null ? "" : bundleDigest;
        languageDigests = Collections.unmodifiableMap(new TreeMap<>(languageDigests));
    }

    public boolean isValid() {
        return bundleDigest.matches("[0-9a-f]{64}") && !languageDigests.isEmpty();
    }

    public boolean matches(StoryDigest other) {
        return other != null
                && isValid()
                && other.isValid()
                && bundleDigest.equals(other.bundleDigest)
                && languageDigests.equals(other.languageDigests);
    }

    public String shortHash() {
        return bundleDigest.length() > 8 ? bundleDigest.substring(0, 8) : bundleDigest;
    }

    public String describeDifference(StoryDigest other) {
        if (other == null || !other.isValid()) {
            return "remote story pack is missing or invalid";
        }
        if (!isValid()) {
            return "local story pack is missing or invalid";
        }
        List<String> missing = new ArrayList<>();
        List<String> extra = new ArrayList<>();
        List<String> mismatched = new ArrayList<>();
        for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
            String remote = other.languageDigests.get(entry.getKey());
            if (remote == null) {
                missing.add(entry.getKey());
            } else if (!entry.getValue().equals(remote)) {
                mismatched.add(entry.getKey());
            }
        }
        for (String lang : other.languageDigests.keySet()) {
            if (!languageDigests.containsKey(lang)) {
                extra.add(lang);
            }
        }
        List<String> parts = new ArrayList<>();
        if (!missing.isEmpty()) {
            parts.add("missing=" + missing);
        }
        if (!extra.isEmpty()) {
            parts.add("extra=" + extra);
        }
        if (!mismatched.isEmpty()) {
            parts.add("mismatched=" + mismatched);
        }
        if (parts.isEmpty() && !bundleDigest.equals(other.bundleDigest)) {
            parts.add("bundleDigest=" + shortHash() + " vs " + other.shortHash());
        }
        return parts.isEmpty() ? "identical" : String.join(", ", parts);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(bundleDigest, MAX_DIGEST_LENGTH);
        int count = Math.min(languageDigests.size(), MAX_LANGUAGES);
        buffer.writeVarInt(count);
        int written = 0;
        for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
            if (written++ >= count) {
                break;
            }
            buffer.writeUtf(entry.getKey(), 64);
            buffer.writeUtf(entry.getValue(), MAX_DIGEST_LENGTH);
        }
    }

    public static StoryDigest read(FriendlyByteBuf buffer) {
        String bundle = buffer.readUtf(MAX_DIGEST_LENGTH);
        int count = Math.min(Math.max(buffer.readVarInt(), 0), MAX_LANGUAGES);
        Map<String, String> langs = new TreeMap<>();
        for (int i = 0; i < count; i++) {
            String lang = buffer.readUtf(64);
            String hash = buffer.readUtf(MAX_DIGEST_LENGTH);
            langs.put(lang, hash);
        }
        return new StoryDigest(bundle, langs);
    }
}

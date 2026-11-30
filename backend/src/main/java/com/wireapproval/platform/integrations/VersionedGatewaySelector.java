package com.wireapproval.platform.integrations;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VersionedGatewaySelector {
    private static final Pattern VERSION_SEGMENT = Pattern.compile("\\.v([0-9]+)(\\.|$)");

    private VersionedGatewaySelector() {}

    public static <T> T selectLatest(List<T> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            throw new IllegalStateException("No gateway implementation registered.");
        }
        return candidates.stream()
                .max(Comparator.comparingInt(candidate -> extractVersion(candidate.getClass().getName())))
                .orElseThrow();
    }

    public static int extractVersion(String classOrPackageName) {
        Matcher matcher = VERSION_SEGMENT.matcher(classOrPackageName);
        int version = 0;
        while (matcher.find()) {
            version = Integer.parseInt(matcher.group(1));
        }
        return version;
    }

    public static String extractVersionTag(Class<?> sliceClass) {
        int version = extractVersion(sliceClass.getPackageName());
        if (version <= 0) {
            throw new IllegalStateException(
                    "Class " + sliceClass.getName() + " does not reside in a versioned .v<N> package.");
        }
        return "v" + version;
    }
}

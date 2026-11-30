package com.wireapproval.platform.integrations;

import java.util.Locale;
import java.util.function.Function;

public final class StepFunctionsArnResolver {
    private StepFunctionsArnResolver() {}

    public static String resolve(String versionTag) {
        return resolve(versionTag, System::getenv);
    }

    public static String resolve(String versionTag, Function<String, String> env) {
        String normalized = versionTag.trim().toLowerCase(Locale.ROOT);
        String explicitVar = "STATE_MACHINE_ARN_" + normalized.toUpperCase(Locale.ROOT);
        String explicitArn = env.apply(explicitVar);
        if (explicitArn != null && !explicitArn.isBlank()) {
            return explicitArn;
        }

        String prefix = env.apply("STATE_MACHINE_ARN_PREFIX");
        if (prefix != null && !prefix.isBlank()) {
            return "v1".equals(normalized) ? prefix : prefix + "-" + normalized;
        }

        String legacy = env.apply("STATE_MACHINE_ARN");
        if (legacy != null && !legacy.isBlank()) {
            return legacy;
        }

        throw new IllegalStateException(
                "No Step Functions ARN configured for slice version " + normalized
                        + " (checked " + explicitVar + ", STATE_MACHINE_ARN_PREFIX, STATE_MACHINE_ARN)");
    }
}

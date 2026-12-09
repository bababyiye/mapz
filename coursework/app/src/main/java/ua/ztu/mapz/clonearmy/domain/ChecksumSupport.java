package ua.ztu.mapz.clonearmy.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Спільна утиліта детермінованого обчислення контрольної суми SHA-256. */
final class ChecksumSupport {
    private ChecksumSupport() {
    }

    static String computePlaythroughChecksum(Level level, List<Recording> recordings,
                                             int finalPlayerX, int finalPlayerY, boolean goalReached) {
        StringBuilder payload = new StringBuilder();
        payload.append(level.getLevelId())
                .append('|').append(level.getVersion())
                .append('|').append(level.getRoundTickLimit())
                .append('|').append(level.getCloneLimit())
                .append('|').append(finalPlayerX)
                .append(',').append(finalPlayerY)
                .append('|').append(goalReached);
        for (Recording rec : recordings) {
            payload.append(";R").append(rec.getRoundNumber())
                    .append('(').append(rec.getDurationTicks()).append("):");
            for (TimedCommand cmd : rec.getCommands()) {
                payload.append(cmd.getTick())
                        .append('#').append(cmd.getOrder())
                        .append('=').append(cmd.getAction().name())
                        .append(',');
            }
        }
        return sha256Hex(payload.toString());
    }

    static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Алгоритм SHA-256 недоступний", e);
        }
    }
}

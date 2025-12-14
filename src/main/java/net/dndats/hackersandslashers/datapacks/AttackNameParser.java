package net.dndats.hackersandslashers.datapacks;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AttackNameParser {

    private static final Pattern FH_PATTERN = Pattern.compile("_fh(\\d+)");

    public static int getFrameHit(String animationName) {
        if (animationName == null || animationName.isEmpty()) return 0;

        Matcher matcher = FH_PATTERN.matcher(animationName);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

}

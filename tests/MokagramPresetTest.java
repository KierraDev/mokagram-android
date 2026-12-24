import org.telegram.messenger.mokagram.MokagramJson;
import org.telegram.messenger.mokagram.MokagramPresetCodec;
import org.telegram.messenger.mokagram.MokagramSettingsRegistry;

import java.util.LinkedHashMap;
import java.util.Map;

public final class MokagramPresetTest {
    private static int checks;

    private static void expect(boolean condition, String label) {
        checks++;
        if (!condition) {
            throw new AssertionError("Check " + checks + " failed: " + label);
        }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) {
        // 1. Export omits defaults and preserves unknown plugin keys
        Map<String, Object> cur = new LinkedHashMap<>();
        cur.put("ghost.enabled", Boolean.TRUE);
        cur.put("player.island", Boolean.FALSE);
        cur.put("ghost.read", Boolean.TRUE); // equals default -> omitted
        cur.put("look.round_bubbles", 24);
        cur.put("ghost.schedule_from", "22:30");

        Map<String, Object> unknown = new LinkedHashMap<>();
        unknown.put("plugin.demo.flag", Boolean.TRUE);

        String exported = MokagramPresetCodec.exportJson(cur, MokagramSettingsRegistry.entries(), unknown);
        Map<String, Object> parsed = MokagramJson.parseObject(exported);
        expect("mokaset".equals(parsed.get("format")), "format=mokaset");
        expect(Integer.valueOf(1).equals(parsed.get("version")), "version=1");
        Map<String, Object> values = (Map<String, Object>) parsed.get("values");
        expect(Boolean.TRUE.equals(values.get("ghost.enabled")), "changed bool exported");
        expect(!values.containsKey("ghost.read"), "default bool omitted");
        expect(Boolean.TRUE.equals(MokagramSettingsRegistry.find("player.island").defaultValue), "island on by default");
        expect(Boolean.FALSE.equals(values.get("player.island")), "disabled island exported");
        expect(Boolean.FALSE.equals(MokagramPresetCodec.previewImport(exported, new LinkedHashMap<>())
                .validKnown.get("player.island")), "disabled island imported");
        expect(Integer.valueOf(24).equals(values.get("look.round_bubbles")), "changed int exported");
        expect("22:30".equals(values.get("ghost.schedule_from")), "changed schedule exported");
        expect(Boolean.TRUE.equals(values.get("plugin.demo.flag")), "unknown key preserved");

        // 2. PreviewImport counts changed, unknown, invalid & handles Desktop/Android formats
        String desktopImport = "{\n"
            + "  \"format\": \"mokaset\",\n"
            + "  \"version\": 1,\n"
            + "  \"values\": {\n"
            + "    \"ghost.enabled\": false,\n"
            + "    \"ghost.read\": \"bad_type\",\n"
            + "    \"look.round_bubbles\": 999,\n"
            + "    \"ghost.schedule_to\": 480,\n"
            + "    \"look.bubble_out_bg\": \"#0A84FF\",\n"
            + "    \"plugin.other.mode\": 2\n"
            + "  }\n"
            + "}\n";
        MokagramPresetCodec.ParseResult preview = MokagramPresetCodec.previewImport(desktopImport, cur);
        expect(preview.ok, "valid import ok");
        expect(preview.summary.invalid == 2, "invalid count == 2");
        expect(preview.summary.unknown == 1, "unknown count == 1");
        expect(preview.summary.changed == 3, "changed count == 3 (enabled, schedule_to, color)");
        expect("08:00".equals(preview.validKnown.get("ghost.schedule_to")), "int minutes converted to HH:MM");
        expect("#0a84ff".equals(preview.validKnown.get("look.bubble_out_bg")), "color lowercased");

        // 3. Version & format rejection
        MokagramPresetCodec.ParseResult newer = MokagramPresetCodec.previewImport(
            "{\"format\":\"mokaset\",\"version\":99,\"values\":{}}", cur);
        expect(!newer.ok && MokagramPresetCodec.ERR_NEWER_VERSION.equals(newer.errorCode), "reject newer version");

        MokagramPresetCodec.ParseResult wrongFmt = MokagramPresetCodec.previewImport(
            "{\"format\":\"other\",\"version\":1,\"values\":{}}", cur);
        expect(!wrongFmt.ok && MokagramPresetCodec.ERR_WRONG_FORMAT.equals(wrongFmt.errorCode), "reject wrong format");

        MokagramPresetCodec.ParseResult broken = MokagramPresetCodec.previewImport("{broken", cur);
        expect(!broken.ok && MokagramPresetCodec.ERR_NOT_OBJECT.equals(broken.errorCode), "reject broken json");

        System.out.println("MokagramPresetTest: " + checks + " checks passed");
    }
}

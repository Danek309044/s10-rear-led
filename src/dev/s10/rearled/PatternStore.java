package dev.s10.rearled;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PatternStore {

    public static final String KEY_RULES_JSON = "custom_pattern_rules_v1";

    public static class Step {
        public String color;
        public int durationMs;

        public Step(String color, int durationMs) {
            this.color = color;
            this.durationMs = durationMs;
        }
    }

    public static class Rule {
        public String id;
        public String name;
        public String keyword;
        public List<String> packages; // empty = All apps
        public String appLabel;       // "All apps", single app name, or "3 apps"
        public boolean enabled;
        public boolean bypassDnd;
        public int repeatCount;
        public List<Step> steps;

        public Rule() {
            this.id = UUID.randomUUID().toString();
            this.name = "";
            this.keyword = "";
            this.packages = new ArrayList<>();
            this.appLabel = "All apps";
            this.enabled = true;
            this.bypassDnd = false;
            this.repeatCount = 2;
            this.steps = new ArrayList<>();
        }
    }

    public static List<Rule> loadRules(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_RULES_JSON, "[]");
        List<Rule> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Rule r = new Rule();
                r.id = o.optString("id", UUID.randomUUID().toString());
                r.name = o.optString("name", "Custom Pattern");
                r.keyword = o.optString("keyword", "");
                r.packages = new ArrayList<>();
                JSONArray pa = o.optJSONArray("packages");
                if (pa != null) {
                    for (int k = 0; k < pa.length(); k++) {
                        String p = pa.optString(k, "");
                        if (!p.isEmpty()) r.packages.add(p);
                    }
                } else {
                    String legacyPkg = o.optString("packageName", "");
                    if (!legacyPkg.isEmpty()) r.packages.add(legacyPkg);
                }
                r.appLabel = o.optString("appLabel", r.packages.isEmpty() ? "All apps" : r.packages.size() + " apps");
                r.enabled = o.optBoolean("enabled", true);
                r.bypassDnd = o.optBoolean("bypassDnd", false);
                r.repeatCount = Math.max(1, Math.min(5, o.optInt("repeatCount", 2)));
                r.steps = new ArrayList<>();
                JSONArray sa = o.optJSONArray("steps");
                if (sa != null) {
                    for (int j = 0; j < sa.length(); j++) {
                        JSONObject so = sa.getJSONObject(j);
                        r.steps.add(new Step(so.optString("color", "RED"), Math.max(100, so.optInt("durationMs", 300))));
                    }
                }
                list.add(r);
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void saveRules(Context ctx, List<Rule> rules) {
        JSONArray arr = new JSONArray();
        try {
            for (Rule r : rules) {
                JSONObject o = new JSONObject();
                o.put("id", r.id);
                o.put("name", r.name);
                o.put("keyword", r.keyword == null ? "" : r.keyword);
                JSONArray pa = new JSONArray();
                if (r.packages != null) {
                    for (String p : r.packages) pa.put(p);
                }
                o.put("packages", pa);
                o.put("appLabel", r.appLabel == null ? "All apps" : r.appLabel);
                o.put("enabled", r.enabled);
                o.put("bypassDnd", r.bypassDnd);
                o.put("repeatCount", r.repeatCount);
                JSONArray sa = new JSONArray();
                for (Step s : r.steps) {
                    JSONObject so = new JSONObject();
                    so.put("color", s.color);
                    so.put("durationMs", s.durationMs);
                    sa.put(so);
                }
                o.put("steps", sa);
                arr.put(o);
            }
        } catch (Exception ignored) {}
        ctx.getSharedPreferences(LedController.PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_RULES_JSON, arr.toString()).apply();
    }

    public static Rule findRuleById(Context ctx, String id) {
        if (id == null) return null;
        for (Rule r : loadRules(ctx)) {
            if (id.equals(r.id)) return r;
        }
        return null;
    }

    public static void upsertRule(Context ctx, Rule rule) {
        List<Rule> list = loadRules(ctx);
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(rule.id)) {
                list.set(i, rule);
                found = true;
                break;
            }
        }
        if (!found) list.add(rule);
        saveRules(ctx, list);
    }

    public static void deleteRule(Context ctx, String id) {
        List<Rule> list = loadRules(ctx);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                list.remove(i);
                break;
            }
        }
        saveRules(ctx, list);
    }

    /**
     * Finds the best matching rule with smart priority:
     * 1) Keyword + specific app
     * 2) Keyword + all apps
     * 3) Specific app (no keyword — replaces plain color!)
     * 4) All apps (no keyword — global custom pattern!)
     */
    public static Rule findMatchingRule(Context ctx, String pkg, String title, String text) {
        String haystack = ((title != null ? title : "") + " " + (text != null ? text : "")).toLowerCase();
        Rule best = null;
        int bestScore = -1;

        for (Rule r : loadRules(ctx)) {
            if (!r.enabled || r.steps == null || r.steps.isEmpty()) continue;

            boolean hasAppFilter = (r.packages != null && !r.packages.isEmpty());
            if (hasAppFilter && !r.packages.contains(pkg)) continue;

            String kw = r.keyword == null ? "" : r.keyword.trim().toLowerCase();
            boolean hasKeyword = !kw.isEmpty();
            if (hasKeyword && !haystack.contains(kw)) continue;

            int score = (hasKeyword ? 2 : 0) + (hasAppFilter ? 1 : 0);
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        return best;
    }
}

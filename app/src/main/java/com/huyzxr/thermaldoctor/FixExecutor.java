package com.huyzxr.thermaldoctor;

import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Whitelisted 100% Safe 1-Tap Fixes for Thermal Doctor (@huyzxr).
 * Never disables thermal sensors, never deletes user data, never stops critical system apps.
 */
public final class FixExecutor {
    private static final Pattern SAFE_MOD = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");
    private static final Pattern SAFE_PKG = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$");

    private static final Set<String> PROTECTED_PKGS = new HashSet<>(Arrays.asList(
            "android", "system", "com.android.systemui", "com.android.phone",
            "com.android.settings", "com.bbk.launcher2", "com.vivo.vhome",
            "com.huyzxr.thermaldoctor", "ai.antigem", "me.weishu.kernelsu",
            "me.bmax.apatch", "com.topjohnwu.magisk"
    ));

    public static JSONObject execute(String fixId, String arg) {
        JSONObject res = new JSONObject();
        try {
            if (!ShellRunner.hasRoot(false)) {
                res.put("ok", false);
                res.put("code", "NO_ROOT");
                res.put("detail", "Root (su) required for 1-tap fix.");
                return res;
            }
            if (fixId == null) fixId = "";
            if (arg == null) arg = "";

            switch (fixId) {
                case "dedup_module":
                    return fixDedupModule(arg.trim());
                case "force_stop":
                    return fixForceStop(arg.trim());
                case "reset_clocks":
                    return fixResetClocks();
                case "cool_boost":
                    return fixCoolBoost();
                case "clear_logcat":
                    return fixClearLogcat();
                case "full_reboot":
                    return fixFullReboot();
                default:
                    res.put("ok", false);
                    res.put("code", "UNKNOWN_FIX");
                    res.put("detail", "Unknown fix action: " + fixId);
                    return res;
            }
        } catch (Throwable t) {
            try {
                res.put("ok", false);
                res.put("code", "ERR");
                res.put("detail", String.valueOf(t.getMessage()));
            } catch (Throwable ignored) {}
            return res;
        }
    }

    private static final Set<String> PROTECTED_MODS = new HashSet<>(Arrays.asList(
            "zygisksu", "rezygisk", "neozygisk", "zygisk_lsposed",
            "lsposed", "shamiko", "tricky_store", "hma_oss_zygisk"
    ));

    /**
     * Kills duplicate daemon copies of a root module (e.g. stacked by Soft Reboots),
     * keeping ONLY the newest process per unique executable+cmdline signature.
     */
    private static JSONObject fixDedupModule(String modName) throws Exception {
        JSONObject res = new JSONObject();
        if (!SAFE_MOD.matcher(modName).matches() || PROTECTED_MODS.contains(modName.toLowerCase())) {
            res.put("ok", false);
            res.put("code", "PROTECTED_APP");
            res.put("detail", "Protected core framework module: " + modName);
            return res;
        }
        String script =
                "MOD='" + modName + "'\n" +
                "TMP_LIST=''\n" +
                "for p in /proc/[0-9]*; do\n" +
                "  pid=\"${p#/proc/}\"\n" +
                "  [ \"$pid\" = \"$$\" ] && continue\n" +
                "  cmd=\"$(tr '\\0' ' ' < \"$p/cmdline\" 2>/dev/null | sed 's/ *$//')\"\n" +
                "  exe=\"$(readlink \"$p/exe\" 2>/dev/null || echo '')\"\n" +
                "  match=0\n" +
                "  case \"$cmd\" in *\"/data/adb/modules/$MOD\"*) match=1 ;; esac\n" +
                "  case \"$exe\" in *\"/data/adb/modules/$MOD\"*) match=1 ;; esac\n" +
                "  [ \"$match\" = \"1\" ] || continue\n" +
                "  sig=\"${exe}::${cmd}\"\n" +
                "  st=\"$(awk '{print $22}' \"$p/stat\" 2>/dev/null || echo 0)\"\n" +
                "  TMP_LIST=\"${TMP_LIST}${st}|${pid}|${sig}\n\"\n" +
                "done\n" +
                "SEEN=''\n" +
                "printf '%s' \"$TMP_LIST\" | sort -t'|' -k1,1nr -k2,2nr | while IFS='|' read -r st pid sig; do\n" +
                "  [ -n \"$pid\" ] || continue\n" +
                "  if printf '%s\n' \"$SEEN\" | grep -Fqx \"$sig\"; then\n" +
                "    kill -TERM \"$pid\" 2>/dev/null || true\n" +
                "    echo \"KILL:$pid\"\n" +
                "  else\n" +
                "    SEEN=\"${SEEN}${sig}\n\"\n" +
                "    echo \"KEEP:$pid\"\n" +
                "  fi\n" +
                "done\n" +
                "sleep 0.4\n";

        ShellRunner.Result r = ShellRunner.runRoot(script, 8000);
        int killed = 0, kept = 0;
        for (String line : r.out.split("\n")) {
            if (line.startsWith("KILL:")) killed++;
            else if (line.startsWith("KEEP:")) kept++;
        }
        res.put("ok", true);
        res.put("code", "DEDUP_OK");
        res.put("killed", killed);
        res.put("kept", kept);
        res.put("module", modName);
        return res;
    }

    /**
     * Safely force-stops a runaway 3rd-party user app (never stops system or protected apps).
     */
    private static JSONObject fixForceStop(String pkg) throws Exception {
        JSONObject res = new JSONObject();
        if (!SAFE_PKG.matcher(pkg).matches() || PROTECTED_PKGS.contains(pkg)) {
            res.put("ok", false);
            res.put("code", "PROTECTED_APP");
            res.put("detail", pkg);
            return res;
        }
        String script =
                "if pm list packages -3 2>/dev/null | grep -qx \"package:" + pkg + "\"; then\n" +
                "  am force-stop '" + pkg + "' && echo STOPPED\n" +
                "else\n" +
                "  echo NOT_USER_APP\n" +
                "fi\n";
        ShellRunner.Result r = ShellRunner.runRoot(script, 6000);
        boolean ok = r.out.contains("STOPPED");
        res.put("ok", ok);
        res.put("code", ok ? "FORCE_STOP_OK" : "PROTECTED_APP");
        res.put("pkg", pkg);
        return res;
    }

    /**
     * Resets stuck CPU min_freq / performance governor and GPU force_no_nap / idle_timer / bus_split
     * back to cool stock defaults without touching thermal safety protection.
     */
    private static JSONObject fixResetClocks() throws Exception {
        JSONObject res = new JSONObject();
        String script =
                "FIXED=0\n" +
                "for p in /sys/devices/system/cpu/cpufreq/policy*; do\n" +
                "  [ -d \"$p\" ] || continue\n" +
                "  gov=\"$(cat \"$p/scaling_governor\" 2>/dev/null)\"\n" +
                "  if [ \"$gov\" = \"performance\" ]; then\n" +
                "    for cand in walt schedutil interactive; do\n" +
                "      if grep -qw \"$cand\" \"$p/scaling_available_governors\" 2>/dev/null; then\n" +
                "        echo \"$cand\" > \"$p/scaling_governor\" 2>/dev/null && FIXED=$((FIXED+1))\n" +
                "        break\n" +
                "      fi\n" +
                "    done\n" +
                "  fi\n" +
                "  hwmin=\"$(cat \"$p/cpuinfo_min_freq\" 2>/dev/null || echo 0)\"\n" +
                "  curmin=\"$(cat \"$p/scaling_min_freq\" 2>/dev/null || echo 0)\"\n" +
                "  hwmax=\"$(cat \"$p/cpuinfo_max_freq\" 2>/dev/null || echo 1)\"\n" +
                "  if [ \"$hwmin\" -gt 0 ] && [ \"$curmin\" -gt $((hwmax * 40 / 100)) ]; then\n" +
                "    echo \"$hwmin\" > \"$p/scaling_min_freq\" 2>/dev/null && FIXED=$((FIXED+1))\n" +
                "  fi\n" +
                "done\n" +
                "G=/sys/class/kgsl/kgsl-3d0\n" +
                "if [ -d \"$G\" ]; then\n" +
                "  [ \"$(cat \"$G/force_no_nap\" 2>/dev/null)\" = \"1\" ] && echo 0 > \"$G/force_no_nap\" 2>/dev/null && FIXED=$((FIXED+1))\n" +
                "  [ \"$(cat \"$G/bus_split\" 2>/dev/null)\" = \"0\" ] && echo 1 > \"$G/bus_split\" 2>/dev/null && FIXED=$((FIXED+1))\n" +
                "  it=\"$(cat \"$G/idle_timer\" 2>/dev/null || echo 80)\"\n" +
                "  case \"$it\" in ''|*[!0-9]*) it=80 ;; esac\n" +
                "  if [ \"$it\" -gt 300 ]; then\n" +
                "    echo 80 > \"$G/idle_timer\" 2>/dev/null && FIXED=$((FIXED+1))\n" +
                "  fi\n" +
                "fi\n" +
                "echo \"FIXED=$FIXED\"\n";
        ShellRunner.Result r = ShellRunner.runRoot(script, 6000);
        int fixed = 0;
        for (String line : r.out.split("\n")) {
            if (line.startsWith("FIXED=")) {
                try { fixed = Integer.parseInt(line.substring(6).trim()); } catch (Exception ignored) {}
            }
        }
        res.put("ok", true);
        res.put("code", "CLOCKS_RESET_OK");
        res.put("fixed", fixed);
        return res;
    }

    /**
     * Gentle non-destructive cooling boost: kills expendable cached background apps + drops clean page caches.
     */
    private static JSONObject fixCoolBoost() throws Exception {
        JSONObject res = new JSONObject();
        String script =
                "am kill-all >/dev/null 2>&1 || true\n" +
                "sync\n" +
                "echo 3 > /proc/sys/vm/drop_caches 2>/dev/null || true\n" +
                "echo COOL_OK\n";
        ShellRunner.Result r = ShellRunner.runRoot(script, 8000);
        res.put("ok", r.out.contains("COOL_OK"));
        res.put("code", "COOL_BOOST_OK");
        return res;
    }

    private static JSONObject fixClearLogcat() throws Exception {
        JSONObject res = new JSONObject();
        ShellRunner.runRoot("logcat -c >/dev/null 2>&1 || true", 4000);
        res.put("ok", true);
        res.put("code", "LOGCAT_CLEARED");
        return res;
    }

    private static JSONObject fixFullReboot() throws Exception {
        JSONObject res = new JSONObject();
        ShellRunner.runRoot("sync; svc power reboot || reboot", 4000);
        res.put("ok", true);
        res.put("code", "REBOOTING");
        return res;
    }
}

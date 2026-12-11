package com.huyzxr.thermaldoctor;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thermal Doctor Core Telemetry & 10-Point Deep Diagnostic Engine (@huyzxr).
 * Supports full Root (su) inspection and safe Non-Root fallback with zero background services.
 */
public final class ThermalEngine {

    private static final String LIVE_ROOT_SCRIPT =
            "echo '@@UPTIME'\n" +
            "cat /proc/uptime 2>/dev/null\n" +
            "cat /proc/loadavg 2>/dev/null\n" +
            "uname -r 2>/dev/null\n" +
            "cat /sys/devices/soc0/machine 2>/dev/null || getprop ro.soc.model 2>/dev/null\n" +
            "echo '@@BAT'\n" +
            "echo \"status=$(cat /sys/class/power_supply/battery/status 2>/dev/null)\"\n" +
            "echo \"temp=$(cat /sys/class/power_supply/battery/temp 2>/dev/null)\"\n" +
            "echo \"cur=$(cat /sys/class/power_supply/battery/current_now 2>/dev/null)\"\n" +
            "echo \"volt=$(cat /sys/class/power_supply/battery/voltage_now 2>/dev/null)\"\n" +
            "echo \"cap=$(cat /sys/class/power_supply/battery/capacity 2>/dev/null)\"\n" +
            "echo '@@ZONES'\n" +
            "for z in /sys/class/thermal/thermal_zone*; do\n" +
            "  [ -r \"$z/type\" ] && [ -r \"$z/temp\" ] || continue\n" +
            "  echo \"$(cat \"$z/type\" 2>/dev/null)|$(cat \"$z/temp\" 2>/dev/null)\"\n" +
            "done\n" +
            "echo '@@CPU'\n" +
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do\n" +
            "  [ -d \"$p\" ] || continue\n" +
            "  echo \"$(basename \"$p\")|$(cat \"$p/scaling_governor\" 2>/dev/null)|$(cat \"$p/scaling_cur_freq\" 2>/dev/null)|$(cat \"$p/scaling_min_freq\" 2>/dev/null)|$(cat \"$p/cpuinfo_min_freq\" 2>/dev/null)|$(cat \"$p/scaling_max_freq\" 2>/dev/null)|$(cat \"$p/cpuinfo_max_freq\" 2>/dev/null)|$(cat \"$p/walt/down_rate_limit_us\" 2>/dev/null)\"\n" +
            "done\n" +
            "echo '@@GPU'\n" +
            "G=/sys/class/kgsl/kgsl-3d0\n" +
            "if [ -d \"$G\" ]; then\n" +
            "  HWMAX=\"$(tr ' ' '\\n' < \"$G/gpu_available_frequencies\" 2>/dev/null | sort -nr | head -n 1)\"\n" +
            "  echo \"adreno|$(cat \"$G/clock_mhz\" 2>/dev/null)|$(cat \"$G/max_clock_mhz\" 2>/dev/null)|${HWMAX}|$(cat \"$G/idle_timer\" 2>/dev/null)|$(cat \"$G/force_no_nap\" 2>/dev/null)|$(cat \"$G/bus_split\" 2>/dev/null)|$(cat \"$G/thermal_pwrlevel\" 2>/dev/null)\"\n" +
            "fi\n" +
            "echo '@@PROCS'\n" +
            "ps -A -o PID,USER,PCPU,RSS,NAME 2>/dev/null | tail -n +2 | sort -k3 -nr | head -n 12\n";

    private static final String DEEP_ROOT_SCRIPT =
            "echo '@@TOP'\n" +
            "top -b -n 2 -d 1 -m 18 2>/dev/null | tail -n 26\n" +
            "echo '@@USERPKGS'\n" +
            "pm list packages -3 2>/dev/null | sed 's/^package://' | tr -d '\\r'\n" +
            "echo '@@MODULES'\n" +
            "for m in /data/adb/modules/*; do\n" +
            "  [ -d \"$m\" ] || continue\n" +
            "  st=ENABLED\n" +
            "  [ -f \"$m/disable\" ] && st=DISABLED\n" +
            "  [ -f \"$m/remove\" ] && st=REMOVE\n" +
            "  nm=\"$(grep '^name=' \"$m/module.prop\" 2>/dev/null | head -n 1 | cut -d= -f2)\"\n" +
            "  ver=\"$(grep '^version=' \"$m/module.prop\" 2>/dev/null | head -n 1 | cut -d= -f2)\"\n" +
            "  echo \"$(basename \"$m\")|$st|$nm|$ver\"\n" +
            "done\n" +
            "echo '@@MODPROCS'\n" +
            "for p in /proc/[0-9]*; do\n" +
            "  pid=\"${p#/proc/}\"\n" +
            "  cmd=\"$(tr '\\0' ' ' < \"$p/cmdline\" 2>/dev/null | sed 's/ *$//')\"\n" +
            "  exe=\"$(readlink \"$p/exe\" 2>/dev/null || echo '')\"\n" +
            "  case \"$cmd\" in *'/data/adb/modules/'*) echo \"$pid|BOTH|${exe}|${cmd}\"; continue ;; esac\n" +
            "  case \"$exe\" in *'/data/adb/modules/'*) echo \"$pid|BOTH|${exe}|${cmd}\" ;; esac\n" +
            "done\n" +
            "echo '@@THERMAL_DAEMON'\n" +
            "for p in /proc/[0-9]*; do\n" +
            "  c=\"$(tr '\\0' ' ' < \"$p/cmdline\" 2>/dev/null) $(cat \"$p/comm\" 2>/dev/null)\"\n" +
            "  case \"$c\" in\n" +
            "    *thermal-engine*|*thermal-service*|*thermal_service*|*mi_thermald*|*horae*|*thermalserviced*|*thermal-hal*|*thermald*)\n" +
            "      echo \"${p#/proc/}|$c\"\n" +
            "      break\n" +
            "      ;;\n" +
            "  esac\n" +
            "done\n" +
            "echo '@@DEX2OAT'\n" +
            "ps -A -o PID,PCPU,NAME 2>/dev/null | grep -iE 'dex2oat|artd' | grep -v grep | head -n 8\n" +
            "echo '@@SS_THREADS'\n" +
            "SS=\"$(pidof system_server 2>/dev/null | awk '{print $1}')\"\n" +
            "if [ -n \"$SS\" ]; then\n" +
            "  ps -T -p \"$SS\" -o TID,PCPU,TIME 2>/dev/null | tail -n +2 | sort -k2 -nr | head -n 8 | while read -r tid pc tm; do\n" +
            "    tn=\"$(cat \"/proc/$SS/task/$tid/comm\" 2>/dev/null || echo '?')\"\n" +
            "    echo \"$tid|$pc|$tm|$tn\"\n" +
            "  done\n" +
            "fi\n" +
            "echo '@@LOGCAT'\n" +
            "logcat -d -t 400 -v epoch 2>/dev/null || logcat -d -t 400 2>/dev/null\n" +
            "echo '@@DMESG'\n" +
            "dmesg 2>/dev/null | grep -iE 'init:.*(exited|restarting|Service|signal)|crash|thermal' | tail -n 60\n";

    public static JSONObject getLiveTelemetry(Context ctx, boolean forceRootCheck) {
        boolean isRoot = ShellRunner.hasRoot(forceRootCheck);
        JSONObject root = new JSONObject();
        try {
            root.put("root", isRoot);
            root.put("brand", Build.BRAND != null ? Build.BRAND : "Android");
            root.put("model", Build.MODEL != null ? Build.MODEL : "");
            root.put("androidVer", Build.VERSION.RELEASE != null ? Build.VERSION.RELEASE : "");
            root.put("uptimeSec", SystemClock.elapsedRealtime() / 1000L);

            // Native Android RAM
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) am.getMemoryInfo(mi);
            long memTotMb = mi.totalMem / (1024L * 1024L);
            long memAvailMb = mi.availMem / (1024L * 1024L);
            long memUsedMb = Math.max(0, memTotMb - memAvailMb);
            root.put("memTotalMb", memTotMb);
            root.put("memUsedMb", memUsedMb);
            root.put("memAvailMb", memAvailMb);
            root.put("memPct", memTotMb > 0 ? Math.round((memUsedMb * 100f) / memTotMb) : 0);

            // Native Android PowerManager Thermal Status & Headroom
            int pmThermStatus = 0;
            float pmHeadroom = -1f;
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                if (Build.VERSION.SDK_INT >= 29) {
                    pmThermStatus = pm.getCurrentThermalStatus();
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        float hr = pm.getThermalHeadroom(10);
                        if (!Float.isNaN(hr) && hr >= 0f) pmHeadroom = hr;
                    } catch (Throwable ignored) {}
                }
            }
            root.put("androidThermalStatus", pmThermStatus);
            root.put("thermalHeadroom", pmHeadroom >= 0 ? Math.round(pmHeadroom * 100f) / 100.0 : -1);

            // Native Battery info (works both root & non-root)
            Intent batIntent = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            double batTempC = 0;
            int batPct = 0;
            double voltV = 0;
            boolean charging = false;
            String batStatus = "Discharging";
            if (batIntent != null) {
                int rawT = batIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
                if (rawT > 0) batTempC = rawT / 10.0;
                int lv = batIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
                int sc = batIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                batPct = sc > 0 ? (lv * 100 / sc) : lv;
                int mv = batIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                if (mv > 0) voltV = mv / 1000.0;
                int st = batIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                if (st == BatteryManager.BATTERY_STATUS_CHARGING) {
                    charging = true;
                    batStatus = "Charging";
                } else if (st == BatteryManager.BATTERY_STATUS_FULL) {
                    batStatus = "Full";
                }
            }
            int currentMa = 0;
            BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                int curRaw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (curRaw != Integer.MIN_VALUE && curRaw != 0) {
                    currentMa = normalizeCurrentMa(curRaw);
                }
            }

            // Collect deeper sysfs telemetry
            double cpuPeakC = 0, cpuAvgC = 0, gpuC = 0, shellC = 0;
            String kernelVer = System.getProperty("os.version", "");
            String socName = Build.HARDWARE != null ? Build.HARDWARE : "";
            double load1 = 0, load5 = 0, load15 = 0;
            JSONArray zonesArr = new JSONArray();
            JSONArray cpusArr = new JSONArray();
            JSONObject gpuObj = new JSONObject();
            JSONArray procsArr = new JSONArray();

            if (isRoot) {
                ShellRunner.Result r = ShellRunner.runRoot(LIVE_ROOT_SCRIPT, 5000);
                Map<String, List<String>> sec = splitSections(r.out);

                List<String> up = sec.get("UPTIME");
                if (up != null) {
                    if (up.size() >= 1) {
                        String[] p = up.get(0).trim().split("\\s+");
                        if (p.length >= 1) {
                            long uSec = (long) parseDoubleSafe(p[0], 0);
                            if (uSec > 0) root.put("uptimeSec", uSec);
                        }
                    }
                    if (up.size() >= 2) {
                        String[] p = up.get(1).trim().split("\\s+");
                        if (p.length >= 3) {
                            load1 = parseDoubleSafe(p[0], 0);
                            load5 = parseDoubleSafe(p[1], 0);
                            load15 = parseDoubleSafe(p[2], 0);
                        }
                    }
                    if (up.size() >= 3 && !up.get(2).trim().isEmpty()) {
                        kernelVer = up.get(2).trim().split("-")[0];
                    }
                    if (up.size() >= 4 && !up.get(3).trim().isEmpty()) {
                        socName = up.get(3).trim();
                    }
                }

                // Battery sysfs refinement
                List<String> bat = sec.get("BAT");
                if (bat != null) {
                    for (String line : bat) {
                        if (line.startsWith("cur=")) {
                            int v = parseIntSafe(line.substring(4), 0);
                            if (v != 0) currentMa = normalizeCurrentMa(v);
                        } else if (line.startsWith("volt=")) {
                            int v = parseIntSafe(line.substring(5), 0);
                            if (v > 100000) voltV = v / 1000000.0;
                            else if (v > 1000) voltV = v / 1000.0;
                        } else if (line.startsWith("temp=")) {
                            int v = parseIntSafe(line.substring(5), 0);
                            if (v > 0 && batTempC <= 0) batTempC = normalizeTempC(v);
                        }
                    }
                }

                // Thermal zones
                List<String> zLines = sec.get("ZONES");
                double cpuSum = 0;
                int cpuCnt = 0;
                if (zLines != null) {
                    for (String line : zLines) {
                        int idx = line.indexOf('|');
                        if (idx <= 0) continue;
                        String zType = line.substring(0, idx).trim();
                        int rawV = parseIntSafe(line.substring(idx + 1).trim(), -999999);
                        double c = normalizeTempC(rawV);
                        if (c < 5.0 || c > 135.0) continue;

                        JSONObject zo = new JSONObject();
                        zo.put("name", zType);
                        zo.put("c", round1(c));
                        zonesArr.put(zo);

                        String low = zType.toLowerCase(Locale.US);
                        if (low.contains("cpuss") || low.startsWith("cpu-") || low.startsWith("cpu_") || low.contains("cluster")) {
                            if (c > cpuPeakC) cpuPeakC = c;
                            cpuSum += c;
                            cpuCnt++;
                        } else if (low.contains("gpuss") || low.startsWith("gpu")) {
                            if (c > gpuC) gpuC = c;
                        } else if (low.equals("tz_shell") || low.equals("tz_game_shell") || low.contains("shell_tmax")
                                || low.contains("skin-therm") || low.contains("quiet_therm") || low.equals("skin")) {
                            if (low.equals("tz_shell") || shellC == 0 || (low.contains("shell") && c > shellC)) {
                                shellC = c;
                            }
                        } else if (low.equals("battery") && batTempC <= 0) {
                            batTempC = c;
                        }
                    }
                }
                if (cpuCnt > 0) cpuAvgC = cpuSum / cpuCnt;

                // CPU policies
                List<String> cLines = sec.get("CPU");
                if (cLines != null) {
                    for (String line : cLines) {
                        String[] p = line.split("\\|", -1);
                        if (p.length < 7) continue;
                        JSONObject co = new JSONObject();
                        int cur = parseIntSafe(p[2], 0) / 1000;
                        int min = parseIntSafe(p[3], 0) / 1000;
                        int hwMin = parseIntSafe(p[4], 0) / 1000;
                        int max = parseIntSafe(p[5], 0) / 1000;
                        int hwMax = parseIntSafe(p[6], 0) / 1000;
                        int downUs = p.length >= 8 ? parseIntSafe(p[7], 0) : 0;
                        co.put("policy", p[0]);
                        co.put("gov", p[1]);
                        co.put("curMhz", cur);
                        co.put("minMhz", min);
                        co.put("hwMinMhz", hwMin);
                        co.put("maxMhz", max);
                        co.put("hwMaxMhz", hwMax);
                        co.put("downUs", downUs);
                        co.put("throttled", hwMax > 0 && max > 0 && max < (hwMax * 90 / 100));
                        cpusArr.put(co);
                    }
                }

                // GPU Adreno
                List<String> gLines = sec.get("GPU");
                if (gLines != null && !gLines.isEmpty()) {
                    String[] p = gLines.get(0).split("\\|", -1);
                    if (p.length >= 8) {
                        int cur = parseIntSafe(p[1], 0);
                        int max = parseIntSafe(p[2], 0);
                        long hwRaw = parseLongSafe(p[3], 0);
                        int hwMax = hwRaw > 100000 ? (int) (hwRaw / 1000000L) : (int) hwRaw;
                        if (hwMax <= 0) hwMax = Math.max(max, 1100);
                        gpuObj.put("present", true);
                        gpuObj.put("curMhz", cur);
                        gpuObj.put("maxMhz", max);
                        gpuObj.put("hwMaxMhz", hwMax);
                        gpuObj.put("idleTimer", parseIntSafe(p[4], 80));
                        gpuObj.put("forceNoNap", parseIntSafe(p[5], 0));
                        gpuObj.put("busSplit", parseIntSafe(p[6], 1));
                        gpuObj.put("thermPwr", parseIntSafe(p[7], 0));
                        gpuObj.put("throttled", hwMax > 0 && max > 0 && max <= (hwMax * 75 / 100));
                    }
                }

                // Live top procs (quick snapshot)
                List<String> pLines = sec.get("PROCS");
                if (pLines != null) {
                    for (String line : pLines) {
                        String[] p = line.trim().split("\\s+", 5);
                        if (p.length < 5) continue;
                        double pcpu = parseDoubleSafe(p[2], 0);
                        if (pcpu <= 0.1) continue;
                        JSONObject po = new JSONObject();
                        po.put("pid", parseIntSafe(p[0], 0));
                        po.put("user", p[1]);
                        po.put("cpu", round1(pcpu));
                        po.put("rssMb", parseIntSafe(p[3], 0) / 1024);
                        po.put("name", p[4]);
                        procsArr.put(po);
                        if (procsArr.length() >= 8) break;
                    }
                }
            } else {
                // Safe Non-Root fallback: read whatever /sys nodes SELinux permits
                readNonRootSysfs(zonesArr, cpusArr);
                for (int i = 0; i < zonesArr.length(); i++) {
                    JSONObject zo = zonesArr.getJSONObject(i);
                    String low = zo.optString("name", "").toLowerCase(Locale.US);
                    double c = zo.optDouble("c", 0);
                    if (low.contains("cpu")) {
                        if (c > cpuPeakC) cpuPeakC = c;
                    } else if (low.contains("gpu")) {
                        if (c > gpuC) gpuC = c;
                    } else if (low.contains("shell") || low.contains("skin")) {
                        if (c > shellC) shellC = c;
                    }
                }
            }

            double powerW = (voltV > 0 && currentMa != 0)
                    ? round1(Math.abs(currentMa) * voltV / 1000.0) : 0.0;

            root.put("kernelVer", kernelVer);
            root.put("socName", socName);
            root.put("cpuPeakC", round1(cpuPeakC));
            root.put("cpuAvgC", round1(cpuAvgC));
            root.put("gpuC", round1(gpuC));
            root.put("shellC", round1(shellC));
            root.put("batTempC", round1(batTempC));
            root.put("batPct", batPct);
            root.put("batStatus", batStatus);
            root.put("charging", charging);
            root.put("voltV", Math.round(voltV * 100.0) / 100.0);
            root.put("currentMa", Math.abs(currentMa));
            root.put("powerW", powerW);
            root.put("load1", Math.round(load1 * 100.0) / 100.0);
            root.put("load5", Math.round(load5 * 100.0) / 100.0);
            root.put("load15", Math.round(load15 * 100.0) / 100.0);
            root.put("zones", zonesArr);
            root.put("cpus", cpusArr);
            root.put("gpu", gpuObj);
            root.put("procs", procsArr);

            int score = computeHealthScore(cpuPeakC, shellC, batTempC, pmThermStatus, load1,
                    Math.abs(currentMa), charging, cpusArr, gpuObj);
            root.put("healthScore", score);
        } catch (Throwable t) {
            try { root.put("error", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
        }
        return root;
    }

    /**
     * Full 10-Point Deep Thermal Diagnosis — catches duplicate module daemons (like COPG),
     * logcat dumpsys storms, runaway apps, system_server spikes, stuck CPU/GPU clocks,
     * missing thermal daemons, ART/dex2oat, init crash-loops, and charging heat!
     */
    public static JSONObject runDeepDiagnosis(Context ctx) {
        JSONObject live = getLiveTelemetry(ctx, true);
        JSONObject report = new JSONObject();
        JSONArray issues = new JSONArray();
        JSONArray modulesArr = new JSONArray();
        JSONArray topProcs = new JSONArray();

        try {
            boolean isRoot = live.optBoolean("root", false);
            report.put("root", isRoot);
            report.put("live", live);

            double cpuPeakC = live.optDouble("cpuPeakC", 0);
            double shellC = live.optDouble("shellC", 0);
            double batTempC = live.optDouble("batTempC", 0);
            int currentMa = live.optInt("currentMa", 0);
            double powerW = live.optDouble("powerW", 0);
            boolean charging = live.optBoolean("charging", false);
            double load1 = live.optDouble("load1", 0);
            long uptimeSec = live.optLong("uptimeSec", 0);
            int pmTherm = live.optInt("androidThermalStatus", 0);
            JSONArray cpus = live.optJSONArray("cpus");
            JSONObject gpu = live.optJSONObject("gpu");

            if (!isRoot) {
                // Non-root diagnostic checks (Battery, Thermal Status, Power Draw, Post-boot)
                addIssue(issues, "NON_ROOT_MODE", "info", "system",
                        "Root: OFF · Safe Mode", new JSONObject(), "", "");
                checkThermalAndPowerCommon(issues, cpuPeakC, shellC, batTempC, pmTherm,
                        currentMa, powerW, charging, uptimeSec, cpus, gpu, false);
                if (issues.length() == 1) {
                    addIssue(issues, "ALL_HEALTHY", "ok", "health",
                            String.format(Locale.US, "Bat %.1f°C · %.1fW", batTempC, powerW),
                            new JSONObject(), "", "");
                }
                report.put("issues", issues);
                report.put("modules", modulesArr);
                report.put("topProcs", topProcs);
                return report;
            }

            // Root Deep Inspection
            ShellRunner.Result r = ShellRunner.runRoot(DEEP_ROOT_SCRIPT, 12000);
            Map<String, List<String>> sec = splitSections(r.out);

            Set<String> userPkgs = new HashSet<>();
            List<String> upLines = sec.get("USERPKGS");
            if (upLines != null) {
                for (String u : upLines) {
                    String s = u.trim();
                    if (!s.isEmpty()) userPkgs.add(s);
                }
            }

            // Parse modules & count per-module running processes
            Map<String, String> modNames = new LinkedHashMap<>();
            Map<String, String> modState = new LinkedHashMap<>();
            Map<String, String> modVer = new LinkedHashMap<>();
            List<String> mLines = sec.get("MODULES");
            boolean hasChargeBoostMod = false;
            if (mLines != null) {
                for (String l : mLines) {
                    String[] p = l.split("\\|", -1);
                    if (p.length >= 4) {
                        modState.put(p[0], p[1]);
                        modNames.put(p[0], p[2].isEmpty() ? p[0] : p[2]);
                        modVer.put(p[0], p[3]);
                        String low = (p[0] + " " + p[2]).toLowerCase(Locale.US);
                        if ("ENABLED".equals(p[1]) && (low.contains("charge") || low.contains("vfcs") || low.contains("fast_chg"))) {
                            hasChargeBoostMod = true;
                        }
                    }
                }
            }

            // CHECK 1: Duplicate Root Module Daemons (Soft-Reboot Stack Bug — e.g. COPG x12!)
            Map<String, Integer> modTotalProcs = new HashMap<>();
            Map<String, Map<String, Integer>> modSigCounts = new HashMap<>();
            List<String> mpLines = sec.get("MODPROCS");
            Pattern modRe = Pattern.compile("/data/adb/modules/([^/\\s]+)");
            if (mpLines != null) {
                for (String l : mpLines) {
                    String[] p = l.split("\\|", 3);
                    if (p.length < 3) continue;
                    String sig = p[2].trim();
                    Matcher m = modRe.matcher(sig);
                    if (!m.find()) continue;
                    String modId = m.group(1);
                    modTotalProcs.put(modId, modTotalProcs.getOrDefault(modId, 0) + 1);
                    Map<String, Integer> sigMap = modSigCounts.computeIfAbsent(modId, k -> new HashMap<>());
                    sigMap.put(sig, sigMap.getOrDefault(sig, 0) + 1);
                }
            }

            // Core multi-process root frameworks (Zygisk/LSPosed) intentionally spawn companion workers
            Set<String> coreFrameworks = new HashSet<>();
            Collections.addAll(coreFrameworks,
                    "zygisksu", "rezygisk", "neozygisk", "zygisk_lsposed",
                    "lsposed", "shamiko", "tricky_store", "hma_oss_zygisk");

            for (String modId : modNames.keySet()) {
                JSONObject mo = new JSONObject();
                int cnt = modTotalProcs.getOrDefault(modId, 0);
                int maxDup = 0;
                Map<String, Integer> sm = modSigCounts.get(modId);
                if (sm != null) {
                    for (int v : sm.values()) if (v > maxDup) maxDup = v;
                }
                boolean isCoreFw = coreFrameworks.contains(modId.toLowerCase(Locale.US));
                mo.put("id", modId);
                mo.put("name", modNames.get(modId));
                mo.put("state", modState.get(modId));
                mo.put("ver", modVer.get(modId));
                mo.put("procCount", cnt);
                mo.put("maxDup", isCoreFw ? Math.min(1, maxDup) : maxDup);
                modulesArr.put(mo);

                if (!isCoreFw && maxDup >= 2) {
                    JSONObject pr = new JSONObject();
                    pr.put("modId", modId);
                    pr.put("modName", modNames.get(modId));
                    pr.put("totalProcs", cnt);
                    pr.put("copies", maxDup);
                    addIssue(issues, "DUP_MODULE_DAEMON", maxDup >= 3 ? "critical" : "warn", "module",
                            modId + ": " + cnt + " procs (" + maxDup + "x)",
                            pr, "dedup_module", modId);
                }
            }

            // CHECK 2: Logcat Spam / dumpsys Storm Detector
            List<String> lcLines = sec.get("LOGCAT");
            if (lcLines != null && lcLines.size() >= 60) {
                double firstEpoch = -1, lastEpoch = -1;
                Map<String, Integer> tagCounts = new HashMap<>();
                int dumpsysCount = 0;
                Pattern epochRe = Pattern.compile("^\\s*(\\d{9,}\\.\\d+)\\s+\\d+\\s+\\d+\\s+[VDIWEFA]\\s+([^:\\s]+)");
                Pattern stdRe = Pattern.compile("^\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d+\\s+\\d+\\s+\\d+\\s+[VDIWEFA]\\s+([^:\\s]+)");
                for (String line : lcLines) {
                    Matcher me = epochRe.matcher(line);
                    String tag = null;
                    if (me.find()) {
                        double ep = parseDoubleSafe(me.group(1), -1);
                        if (ep > 0) {
                            if (firstEpoch < 0) firstEpoch = ep;
                            lastEpoch = ep;
                        }
                        tag = me.group(2);
                    } else {
                        Matcher ms = stdRe.matcher(line);
                        if (ms.find()) tag = ms.group(1);
                    }
                    if (tag != null) {
                        tagCounts.put(tag, tagCounts.getOrDefault(tag, 0) + 1);
                        if ("dumpsys".equalsIgnoreCase(tag)) dumpsysCount++;
                    }
                }
                double spanSec = (firstEpoch > 0 && lastEpoch > firstEpoch) ? (lastEpoch - firstEpoch) : -1;
                double lps = (spanSec > 0.05) ? (lcLines.size() / spanSec) : 0;

                String topTag = "";
                int topCnt = 0;
                for (Map.Entry<String, Integer> e : tagCounts.entrySet()) {
                    if (e.getValue() > topCnt) {
                        topCnt = e.getValue();
                        topTag = e.getKey();
                    }
                }
                int pct = (topCnt * 100) / Math.max(1, lcLines.size());
                if (dumpsysCount >= 30 || lps >= 60.0 || (pct >= 40 && lps >= 20.0)) {
                    JSONObject pr = new JSONObject();
                    pr.put("tag", dumpsysCount >= 30 ? "dumpsys" : topTag);
                    pr.put("count", dumpsysCount >= 30 ? dumpsysCount : topCnt);
                    pr.put("total", lcLines.size());
                    pr.put("lps", Math.round(lps));
                    String ev = (dumpsysCount >= 30 ? "dumpsys" : topTag) + ": "
                            + (dumpsysCount >= 30 ? dumpsysCount : topCnt) + "/" + lcLines.size()
                            + (lps > 0 ? " (~" + Math.round(lps) + " lines/s)" : "");
                    addIssue(issues, "LOGCAT_STORM", (dumpsysCount >= 40 || lps >= 100) ? "critical" : "warn",
                            "logcat", ev, pr, "clear_logcat", "");
                }
            }

            // CHECK 3: Live Top CPU Consumers (real 1s delta from top -b -n 2 -d 1)
            List<String> topLines = sec.get("TOP");
            double sysServerCpu = 0;
            double sfCpu = 0;
            double sysKernelPct = 0;
            if (topLines != null) {
                for (String line : topLines) {
                    String t = line.trim();
                    if (t.contains("%cpu") && t.contains("%sys")) {
                        Matcher ms = Pattern.compile("(\\d+)%sys").matcher(t);
                        if (ms.find()) sysKernelPct = parseDoubleSafe(ms.group(1), 0);
                        continue;
                    }
                    // Toybox top row: PID USER PR NI VIRT RES SHR S %CPU %MEM TIME+ ARGS...
                    if (!t.isEmpty() && Character.isDigit(t.charAt(0))) {
                        String[] cols = t.split("\\s+", 12);
                        if (cols.length >= 12) {
                            int pid = parseIntSafe(cols[0], 0);
                            String user = cols[1];
                            double pcpu = parseDoubleSafe(cols[8], 0);
                            String args = cols[11];
                            String procName = args.split("\\s+")[0];
                            if (procName.equals("top") || procName.equals("sh") || procName.equals("ps")) continue;

                            JSONObject po = new JSONObject();
                            po.put("pid", pid);
                            po.put("user", user);
                            po.put("cpu", round1(pcpu));
                            po.put("res", cols[5]);
                            po.put("name", procName);
                            po.put("isUserApp", userPkgs.contains(procName));
                            topProcs.put(po);

                            if (procName.equals("system_server")) sysServerCpu = pcpu;
                            if (procName.equals("surfaceflinger")) sfCpu = pcpu;

                            if (userPkgs.contains(procName) && pcpu >= 55.0
                                    && !procName.equals("com.huyzxr.thermaldoctor")
                                    && !procName.equals("ai.antigem")) {
                                JSONObject pr = new JSONObject();
                                pr.put("pkg", procName);
                                pr.put("pid", pid);
                                pr.put("cpu", round1(pcpu));
                                addIssue(issues, "RUNAWAY_USER_APP", pcpu >= 110.0 ? "critical" : "warn", "cpu",
                                        procName + " · " + round1(pcpu) + "% CPU (PID " + pid + ")",
                                        pr, "force_stop", procName);
                            }
                        }
                    }
                }
            }

            // CHECK 4: High system_server / kernel sys% CPU
            if (sysServerCpu >= 85.0 || sysKernelPct >= 260.0) {
                String hotThread = "";
                List<String> ssLines = sec.get("SS_THREADS");
                if (ssLines != null && !ssLines.isEmpty()) {
                    String[] p = ssLines.get(0).split("\\|");
                    if (p.length >= 4) hotThread = p[3] + " (" + p[1] + "%)";
                }
                JSONObject pr = new JSONObject();
                pr.put("ssCpu", round1(sysServerCpu));
                pr.put("sysPct", Math.round(sysKernelPct));
                pr.put("sfCpu", round1(sfCpu));
                pr.put("hotThread", hotThread);
                addIssue(issues, "HIGH_SYSTEM_SERVER", (sysServerCpu >= 130.0 || sysKernelPct >= 380.0) ? "critical" : "warn",
                        "system",
                        "system_server " + round1(sysServerCpu) + "% · sys " + Math.round(sysKernelPct) + "%"
                                + (hotThread.isEmpty() ? "" : " · " + hotThread),
                        pr, "", "");
            }

            // CHECK 5: Stuck CPU Min-Freq / Performance Governor / GPU idle_timer / force_no_nap
            List<String> stuckItems = new ArrayList<>();
            if (cpus != null) {
                for (int i = 0; i < cpus.length(); i++) {
                    JSONObject c = cpus.getJSONObject(i);
                    String gov = c.optString("gov", "");
                    int minM = c.optInt("minMhz", 0);
                    int hwMax = c.optInt("hwMaxMhz", 0);
                    if ("performance".equals(gov)) {
                        stuckItems.add(c.optString("policy") + " gov=performance");
                    } else if (hwMax > 0 && minM > (hwMax * 45 / 100)) {
                        stuckItems.add(c.optString("policy") + " min=" + minM + "MHz");
                    }
                }
            }
            if (gpu != null && gpu.optBoolean("present", false)) {
                if (gpu.optInt("forceNoNap", 0) == 1) stuckItems.add("GPU force_no_nap=1");
                if (gpu.optInt("idleTimer", 80) > 400) stuckItems.add("GPU idle_timer=" + gpu.optInt("idleTimer") + "ms");
                if (gpu.optInt("busSplit", 1) == 0 && (cpuPeakC >= 68 || batTempC >= 38)) stuckItems.add("GPU bus_split=0");
            }
            if (!stuckItems.isEmpty()) {
                JSONObject pr = new JSONObject();
                pr.put("items", joinStrings(stuckItems, ", "));
                addIssue(issues, "STUCK_CLOCKS_GPU", "warn", "clocks",
                        joinStrings(stuckItems, " · "), pr, "reset_clocks", "");
            }

            // CHECK 6: Thermal Daemon Integrity Check
            List<String> tdLines = sec.get("THERMAL_DAEMON");
            if (tdLines == null || tdLines.isEmpty()) {
                addIssue(issues, "THERMAL_DAEMON_MISSING", "critical", "thermal",
                        "thermal-engine / thermal-service: NOT FOUND", new JSONObject(), "", "");
            }

            // CHECK 7: ART / dex2oat / Post-boot JIT
            List<String> dexLines = sec.get("DEX2OAT");
            boolean dexActive = false;
            if (dexLines != null) {
                for (String dl : dexLines) {
                    if (dl.contains("dex2oat")) {
                        dexActive = true;
                        break;
                    }
                }
            }
            if (dexActive || uptimeSec < 600) {
                JSONObject pr = new JSONObject();
                pr.put("dexActive", dexActive);
                pr.put("uptimeMin", Math.max(1, uptimeSec / 60));
                addIssue(issues, "ART_OR_POSTBOOT", "info", "art",
                        (dexActive ? "dex2oat active" : "uptime " + Math.max(1, uptimeSec / 60) + " min"),
                        pr, "", "");
            }

            // CHECK 8: Init Native Service Crash-Loop in dmesg
            List<String> dmLines = sec.get("DMESG");
            if (dmLines != null && !dmLines.isEmpty()) {
                Map<String, Integer> svcRestarts = new HashMap<>();
                Pattern svcRe = Pattern.compile("Service '([^']+)' .*?(exited|signal|restarting)");
                for (String dl : dmLines) {
                    Matcher m = svcRe.matcher(dl);
                    if (m.find()) {
                        String svc = m.group(1);
                        if (!svc.equals("artd") && !svc.equals("vsp_service")) {
                            svcRestarts.put(svc, svcRestarts.getOrDefault(svc, 0) + 1);
                        }
                    }
                }
                for (Map.Entry<String, Integer> e : svcRestarts.entrySet()) {
                    if (e.getValue() >= 3) {
                        JSONObject pr = new JSONObject();
                        pr.put("service", e.getKey());
                        pr.put("restarts", e.getValue());
                        addIssue(issues, "INIT_CRASH_LOOP", "warn", "system",
                                e.getKey() + " (" + e.getValue() + "x)", pr, "", "");
                    }
                }
            }

            // CHECK 9 & 10: Thermal Throttling, Power Draw / Charging Heat, High Load Avg
            checkThermalAndPowerCommon(issues, cpuPeakC, shellC, batTempC, pmTherm,
                    currentMa, powerW, charging, uptimeSec, cpus, gpu, hasChargeBoostMod);

            if (load1 >= 16.0 && uptimeSec >= 600) {
                JSONObject pr = new JSONObject();
                pr.put("load1", load1);
                addIssue(issues, "HIGH_LOAD_AVG", load1 >= 28.0 ? "critical" : "warn", "cpu",
                        String.format(Locale.US, "Load Avg: %.1f", load1), pr, "cool_boost", "");
            }

            // If no critical or warn issue found, add ALL_HEALTHY card
            boolean hasBad = false;
            for (int i = 0; i < issues.length(); i++) {
                String sev = issues.getJSONObject(i).optString("severity");
                if ("critical".equals(sev) || "warn".equals(sev)) {
                    hasBad = true;
                    break;
                }
            }
            if (!hasBad) {
                addIssue(issues, "ALL_HEALTHY", "ok", "health",
                        String.format(Locale.US, "CPU %.1f°C · Bat %.1f°C · %.1fW", cpuPeakC, batTempC, powerW),
                        new JSONObject(), "", "");
            }

            // Sort issues: critical -> warn -> info -> ok
            List<JSONObject> sorted = new ArrayList<>();
            for (int i = 0; i < issues.length(); i++) sorted.add(issues.getJSONObject(i));
            Collections.sort(sorted, Comparator.comparingInt(o -> sevRank(o.optString("severity"))));
            JSONArray sortedArr = new JSONArray();
            for (JSONObject o : sorted) sortedArr.put(o);

            report.put("issues", sortedArr);
            report.put("modules", modulesArr);
            report.put("topProcs", topProcs);
        } catch (Throwable t) {
            try { report.put("error", String.valueOf(t.getMessage())); } catch (Throwable ignored) {}
        }
        return report;
    }

    private static void checkThermalAndPowerCommon(
            JSONArray issues, double cpuPeakC, double shellC, double batTempC, int pmTherm,
            int currentMa, double powerW, boolean charging, long uptimeSec,
            JSONArray cpus, JSONObject gpu, boolean hasChargeBoostMod) throws Exception {

        // Thermal Throttling Check
        boolean gpuThrot = gpu != null && gpu.optBoolean("throttled", false);
        boolean cpuThrot = false;
        StringBuilder throtEv = new StringBuilder();
        if (gpuThrot) {
            throtEv.append("GPU ").append(gpu.optInt("maxMhz")).append("/").append(gpu.optInt("hwMaxMhz")).append(" MHz");
        }
        if (cpus != null) {
            for (int i = 0; i < cpus.length(); i++) {
                JSONObject c = cpus.getJSONObject(i);
                if (c.optBoolean("throttled", false)) {
                    cpuThrot = true;
                    if (throtEv.length() > 0) throtEv.append(" · ");
                    throtEv.append(c.optString("policy")).append(" ")
                            .append(c.optInt("maxMhz")).append("/").append(c.optInt("hwMaxMhz")).append(" MHz");
                }
            }
        }
        if (gpuThrot || cpuThrot || pmTherm >= 2 || cpuPeakC >= 78.0 || shellC >= 44.0) {
            JSONObject pr = new JSONObject();
            pr.put("cpuPeakC", cpuPeakC);
            pr.put("shellC", shellC);
            pr.put("batTempC", batTempC);
            pr.put("pmTherm", pmTherm);
            if (throtEv.length() == 0) {
                throtEv.append(String.format(Locale.US, "CPU %.1f°C · Shell %.1f°C · Bat %.1f°C", cpuPeakC, shellC, batTempC));
            }
            boolean severe = (gpuThrot && gpu.optInt("maxMhz", 999) <= gpu.optInt("hwMaxMhz", 1100) * 55 / 100)
                    || cpuPeakC >= 85.0 || batTempC >= 42.0 || pmTherm >= 3;
            addIssue(issues, "THERMAL_THROTTLING", severe ? "critical" : "warn", "thermal",
                    throtEv.toString(), pr, "cool_boost", "");
        }

        // High Power Draw or Charging Heat
        if (charging && batTempC >= 39.5) {
            JSONObject pr = new JSONObject();
            pr.put("batTempC", batTempC);
            pr.put("powerW", powerW);
            pr.put("hasChargeBoost", hasChargeBoostMod);
            addIssue(issues, "CHARGING_HEAT", batTempC >= 42.5 ? "critical" : "warn", "battery",
                    String.format(Locale.US, "Charging · Bat %.1f°C · %.1fW", batTempC, powerW),
                    pr, "", "");
        } else if (!charging && (currentMa >= 1800 || powerW >= 7.2)) {
            JSONObject pr = new JSONObject();
            pr.put("currentMa", currentMa);
            pr.put("powerW", powerW);
            addIssue(issues, "HIGH_POWER_DRAIN", currentMa >= 2400 ? "critical" : "warn", "battery",
                    String.format(Locale.US, "%d mA (%.1fW)", currentMa, powerW),
                    pr, "cool_boost", "");
        }
    }

    private static void addIssue(JSONArray arr, String id, String severity, String category,
                                 String evidence, JSONObject params, String fixId, String fixArg) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("severity", severity);
        o.put("category", category);
        o.put("evidence", evidence);
        o.put("params", params != null ? params : new JSONObject());
        o.put("fixId", fixId != null ? fixId : "");
        o.put("fixArg", fixArg != null ? fixArg : "");
        arr.put(o);
    }

    private static int computeHealthScore(double cpuC, double shellC, double batC, int pmTherm,
                                          double load1, int curMa, boolean charging,
                                          JSONArray cpus, JSONObject gpu) {
        int score = 100;
        if (cpuC > 55) score -= (int) Math.min(40, (cpuC - 55) * 1.1);
        if (shellC > 38) score -= (int) Math.min(25, (shellC - 38) * 2.4);
        if (batC > 36) score -= (int) Math.min(25, (batC - 36) * 3.5);
        if (pmTherm >= 2) score -= pmTherm * 8;
        if (load1 > 10) score -= (int) Math.min(20, (load1 - 10) * 0.8);
        if (!charging && curMa > 1500) score -= Math.min(15, (curMa - 1500) / 100);
        if (gpu != null && gpu.optBoolean("throttled", false)) score -= 12;
        if (cpus != null) {
            for (int i = 0; i < cpus.length(); i++) {
                if (cpus.optJSONObject(i) != null && cpus.optJSONObject(i).optBoolean("throttled", false)) {
                    score -= 6;
                }
            }
        }
        return Math.max(5, Math.min(100, score));
    }

    private static void readNonRootSysfs(JSONArray zonesArr, JSONArray cpusArr) {
        File tzDir = new File("/sys/class/thermal");
        File[] files = tzDir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.getName().startsWith("thermal_zone")) continue;
                String tp = readFirstLine(new File(f, "type"));
                String tv = readFirstLine(new File(f, "temp"));
                if (tp == null || tv == null) continue;
                double c = normalizeTempC(parseIntSafe(tv, -999999));
                if (c < 5 || c > 135) continue;
                try {
                    JSONObject zo = new JSONObject();
                    zo.put("name", tp);
                    zo.put("c", round1(c));
                    zonesArr.put(zo);
                } catch (Exception ignored) {}
            }
        }
        File cpuDir = new File("/sys/devices/system/cpu/cpufreq");
        File[] pols = cpuDir.listFiles();
        if (pols != null) {
            for (File p : pols) {
                if (!p.getName().startsWith("policy")) continue;
                int cur = parseIntSafe(readFirstLine(new File(p, "scaling_cur_freq")), 0) / 1000;
                int min = parseIntSafe(readFirstLine(new File(p, "scaling_min_freq")), 0) / 1000;
                int hwMin = parseIntSafe(readFirstLine(new File(p, "cpuinfo_min_freq")), 0) / 1000;
                int max = parseIntSafe(readFirstLine(new File(p, "scaling_max_freq")), 0) / 1000;
                int hwMax = parseIntSafe(readFirstLine(new File(p, "cpuinfo_max_freq")), 0) / 1000;
                String gov = readFirstLine(new File(p, "scaling_governor"));
                if (cur <= 0 && hwMax <= 0) continue;
                try {
                    JSONObject co = new JSONObject();
                    co.put("policy", p.getName());
                    co.put("gov", gov != null ? gov : "unknown");
                    co.put("curMhz", cur);
                    co.put("minMhz", min);
                    co.put("hwMinMhz", hwMin);
                    co.put("maxMhz", max);
                    co.put("hwMaxMhz", hwMax);
                    co.put("downUs", 0);
                    co.put("throttled", hwMax > 0 && max > 0 && max < (hwMax * 90 / 100));
                    cpusArr.put(co);
                } catch (Exception ignored) {}
            }
        }
    }

    private static String readFirstLine(File f) {
        if (!f.canRead()) return null;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line = br.readLine();
            return line != null ? line.trim() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Map<String, List<String>> splitSections(String text) {
        Map<String, List<String>> map = new HashMap<>();
        String cur = null;
        for (String line : text.split("\n")) {
            if (line.startsWith("@@")) {
                cur = line.substring(2).trim();
                map.put(cur, new ArrayList<>());
            } else if (cur != null) {
                map.get(cur).add(line);
            }
        }
        return map;
    }

    private static int sevRank(String s) {
        if ("critical".equals(s)) return 0;
        if ("warn".equals(s)) return 1;
        if ("info".equals(s)) return 2;
        return 3;
    }

    private static int normalizeCurrentMa(int raw) {
        int abs = Math.abs(raw);
        // Qualcomm/Android reports microamps (e.g. 1200000 uA = 1200 mA); some devices report mA directly
        return abs > 20000 ? (abs / 1000) : abs;
    }

    private static double normalizeTempC(int raw) {
        if (raw <= -10000 || raw == 0) return -1;
        if (Math.abs(raw) > 1000) return raw / 1000.0;
        if (Math.abs(raw) > 150) return raw / 10.0;
        return raw;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static int parseIntSafe(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }

    private static long parseLongSafe(String s, long def) {
        if (s == null) return def;
        try { return Long.parseLong(s.trim()); } catch (Throwable t) { return def; }
    }

    private static double parseDoubleSafe(String s, double def) {
        if (s == null) return def;
        try { return Double.parseDouble(s.trim()); } catch (Throwable t) { return def; }
    }

    private static String joinStrings(List<String> list, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(list.get(i));
        }
        return sb.toString();
    }
}

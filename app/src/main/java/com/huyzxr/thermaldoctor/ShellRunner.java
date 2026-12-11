package com.huyzxr.thermaldoctor;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Safe Root (su) & Non-Root shell command runner with strict timeout.
 * Zero background daemons; every invocation exits cleanly.
 */
public final class ShellRunner {
    private static volatile Boolean cachedRoot = null;

    public static final class Result {
        public final int code;
        public final String out;
        public final String err;

        public Result(int code, String out, String err) {
            this.code = code;
            this.out = out != null ? out : "";
            this.err = err != null ? err : "";
        }

        public boolean ok() {
            return code == 0;
        }
    }

    public static boolean hasRoot(boolean forceRecheck) {
        if (!forceRecheck && cachedRoot != null) {
            return cachedRoot;
        }
        Result r = exec(true, "id -u", 4000);
        boolean granted = r.ok() && r.out.trim().equals("0");
        cachedRoot = granted;
        return granted;
    }

    public static Result runRoot(String script, long timeoutMs) {
        return exec(true, script, timeoutMs);
    }

    public static Result runLocal(String script, long timeoutMs) {
        return exec(false, script, timeoutMs);
    }

    public static Result runBest(String script, long timeoutMs) {
        return hasRoot(false) ? exec(true, script, timeoutMs) : exec(false, script, timeoutMs);
    }

    private static Result exec(boolean asRoot, String script, long timeoutMs) {
        Process proc = null;
        try {
            ProcessBuilder pb = asRoot
                    ? new ProcessBuilder("su")
                    : new ProcessBuilder("/system/bin/sh");
            pb.redirectErrorStream(false);
            proc = pb.start();

            final Process p = proc;
            final StringBuilder outBuf = new StringBuilder();
            final StringBuilder errBuf = new StringBuilder();

            Thread tOut = new Thread(() -> readAll(p.getInputStream(), outBuf));
            Thread tErr = new Thread(() -> readAll(p.getErrorStream(), errBuf));
            tOut.start();
            tErr.start();

            try (OutputStream os = p.getOutputStream()) {
                os.write((script + "\nexit\n").getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            boolean finished = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!finished) {
                p.destroyForcibly();
                tOut.join(400);
                tErr.join(400);
                return new Result(-1, outBuf.toString(), "TIMEOUT");
            }
            tOut.join(600);
            tErr.join(600);
            return new Result(p.exitValue(), outBuf.toString(), errBuf.toString());
        } catch (Throwable t) {
            if (proc != null) {
                try { proc.destroyForcibly(); } catch (Throwable ignored) {}
            }
            return new Result(-2, "", String.valueOf(t.getMessage()));
        }
    }

    private static void readAll(java.io.InputStream is, StringBuilder sb) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = br.read(buf)) != -1) {
                if (sb.length() < 512_000) {
                    sb.append(buf, 0, n);
                }
            }
        } catch (Throwable ignored) {}
    }
}

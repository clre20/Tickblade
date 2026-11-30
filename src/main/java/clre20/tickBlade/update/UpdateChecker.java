package clre20.tickBlade.update;


import java.util.concurrent.CompletableFuture;

/**
 * 向 GitHub Releases 檢查最新正式版本。
 * 讀 github.com/&lt;repo&gt;/releases/latest 的轉址（不走 API，不受每小時 60 次限制）。
 * 結果快取 10 分鐘；不定時輪詢；查詢時才用一條虛擬執行緒，沒有常駐執行緒。
 */
public final class UpdateChecker {

    public enum State { NEWER, LATEST, DEV, FAILED }

    /** reasonKey：messages.yml 的 version.reason-* ，code 為 HTTP 狀態碼 */
    public record Result(State state, String latest, String url, String reasonKey, int code) {
    }

    private static final String REPO = "clre20/TickBlade";
    private static final String PAGE = "https://github.com/clre20/TickBlade/releases/latest";
    private static final long CACHE_MS = 10 * 60 * 1000L;

    private final String currentVersion;

    private volatile Result cached;
    private volatile long cachedAt;
    private CompletableFuture<Result> inFlight;

    public UpdateChecker(String currentVersion) {
        this.currentVersion = strip(currentVersion);
    }

    public Result cached() {
        Result r = cached;
        return r != null && System.currentTimeMillis() - cachedAt < CACHE_MS ? r : null;
    }

    /** 最近一次的結果（不管是否過期），給登入提醒用 */
    public Result last() {
        return cached;
    }

    public synchronized CompletableFuture<Result> check() {
        Result c = cached();
        if (c != null) return CompletableFuture.completedFuture(c);
        if (inFlight != null && !inFlight.isDone()) return inFlight;
        inFlight = UpdateLookup.latest(REPO, "TickBlade/" + currentVersion)
                .handle(this::toResult)
                .thenApply(r -> {
                    cached = r;
                    cachedAt = System.currentTimeMillis();
                    return r;
                });
        return inFlight;
    }

    private Result toResult(String tag, Throwable err) {
        if (err != null) return new Result(State.FAILED, null, PAGE, "version.reason-network", 0);
        if (tag == null) return new Result(State.FAILED, null, PAGE, "version.reason-no-release", 404);
        int cmp = compare(tag, currentVersion);
        State st = cmp > 0 ? State.NEWER : cmp == 0 ? State.LATEST : State.DEV;
        return new Result(st, tag, "https://github.com/" + REPO + "/releases/tag/v" + tag, null, 200);
    }

    public String currentVersion() {
        return currentVersion;
    }

    /** 沒有常駐執行緒，不需要關閉。 */
    public void shutdown() {
    }

    static String strip(String v) {
        if (v == null) return "0";
        v = v.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        return v;
    }

    /** 逐段比對數字（1.10.0 > 1.9.9），非數字部分視為 0 */
    static int compare(String a, String b) {
        String[] pa = a.split("[.\\-+]");
        String[] pb = b.split("[.\\-+]");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? parse(pa[i]) : 0;
            int y = i < pb.length ? parse(pb[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.replaceAll("\\D", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

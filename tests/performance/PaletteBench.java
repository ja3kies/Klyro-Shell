import com.oryn.terminal.ui.*;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;

/** One trace of typing into the shipped palette: model filtering and ranking, without Compose. */
public final class PaletteBench {
    private static final List<String> PINS = Arrays.asList("pwd", "pkg install");
    private static final List<String> RECENT = Arrays.asList("git status", "ls");
    private static final String[] TRACE = {"p", "pk", "pkg", "pkg i", "pkg in", "pkg install", "  GIT\u00a0s", "storage", "absent"};
    private static long trace() {
        long digest = 17;
        for (String query : TRACE) {
            for (var entry : KlyroCommandQuickAccess.rank(KlyroCommandCatalog.search(query), PINS, RECENT, query))
                digest = 31 * digest + entry.command.hashCode();
            digest *= 7;
        }
        return digest;
    }
    public static void main(String[] args) {
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().getId(), digest = trace();
        for (int i = 0; i < 500; i++) if (trace() != digest) throw new AssertionError();
        long[] times = new long[9], sizes = new long[9];
        for (int i = 0; i < times.length; i++) {
            long bytes = bean.getThreadAllocatedBytes(tid), start = System.nanoTime();
            for (int j = 0; j < 150; j++) if (trace() != digest) throw new AssertionError();
            times[i] = (System.nanoTime() - start) / 150;
            sizes[i] = (bean.getThreadAllocatedBytes(tid) - bytes) / 150;
        }
        Arrays.sort(times); Arrays.sort(sizes);
        System.out.printf("ns/trace=%d bytes/trace=%d digest=%016x%n", times[4], sizes[4], digest);
    }
}

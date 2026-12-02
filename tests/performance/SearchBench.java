import com.oryn.terminal.ui.TranscriptSearch;
import com.termux.terminal.TerminalBuffer;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import com.sun.management.ThreadMXBean;

public class SearchBench {
    private static final int COLUMNS = 96, ROWS = 36, HISTORY = 12000;
    private static volatile long sink;
    public static void main(String[] args) {
        String text = switch (args[0]) {
            case "dense" -> "W warning warn WARNING warning warn WARNING warning warn WARNING warning warn";
            case "prefix", "interior" -> "a".repeat(COLUMNS);
            case "sparse" -> "2026 Gradle request completed successfully. Time elapsed 2ms, 24 tasks skipped.";
            default -> throw new IllegalArgumentException(args[0]);
        };
        boolean prefix = args[0].equals("prefix") || args[0].equals("interior");
        String query = args[0].equals("interior") ? "a".repeat(126) + "ba" : prefix ? "a".repeat(127) + "b" : "warn";
        int page = Integer.parseInt(args[1]);
        var screen = new TerminalBuffer(COLUMNS, HISTORY + ROWS, ROWS);
        long style = screen.getStyleAt(0, 0);
        for (int i = 0; i < HISTORY; i++) {
            String line = args[0].equals("sparse") && i % 25 == 0 ? text + " warning" : text;
            for (int c = 0; c < line.length(); c++) screen.setChar(c, ROWS - 1, line.charAt(c), style);
            if (prefix && i % 4 != 3) screen.setLineWrap(ROWS - 1);
            screen.scrollDownOneLine(0, ROWS, style);
        }
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        int warmup = prefix ? 10 : 100;
        int batch = prefix ? 5 : 30;
        for (int i = 0; i < warmup; i++) consume(screen, page, query);
        long[] duration = new long[9], allocation = new long[9], cpu = new long[9];
        for (int i = 0; i < duration.length; i++) {
            long startBytes = bean.getThreadAllocatedBytes(Thread.currentThread().getId());
            long startCpu = bean.getCurrentThreadCpuTime();
            long begin = System.nanoTime();
            for (int n = 0; n < batch; n++) consume(screen, page, query);
            duration[i] = (System.nanoTime() - begin) / batch;
            cpu[i] = (bean.getCurrentThreadCpuTime() - startCpu) / batch;
            allocation[i] = (bean.getThreadAllocatedBytes(Thread.currentThread().getId()) - startBytes) / batch;
        }
        Arrays.sort(duration);
        Arrays.sort(allocation);
        Arrays.sort(cpu);
        var r = TranscriptSearch.scanPage(screen, COLUMNS, ROWS, query, false, page);
        System.out.printf("%s %d ns=%d bytes=%d total=%d ordinal=%d digest=%d cpuNs=%d%n", args[0], page,
            duration[4], allocation[4], r.totalCount, r.firstOrdinal, sink, cpu[4]);
    }
    private static void consume(TerminalBuffer screen, int page, String query) {
        var r = TranscriptSearch.scanPage(screen, COLUMNS, ROWS, query, false, page);
        long digest = r.totalCount * 31L + r.firstOrdinal;
        for (var x : r.newest) digest = 31 * digest + x.row + x.logicalOffset + x.preview.hashCode();
        sink = digest;
    }
}

package com.oryn.terminal.termux;

import java.io.File;
import java.io.IOException;

/** An optional offline chart helper, not a graphics protocol or package installer. */
public final class KlyroChart {
    private KlyroChart() {}

    public static String helperScript() {
        return """
                #!/data/data/com.termux/files/usr/bin/bash
                # KLYRO_CHART_V1
                set -o pipefail
                export LC_ALL=C
                
                usage() {
                    printf '%s\\n' 'Usage: klyro-chart [--ascii] [--width 8..60] [--demo]' \\
                        'Read 1 to 256 finite decimals from stdin, separated by whitespace (8 KiB maximum).' \\
                        'Example: printf "%s\\n" 3 6 5 11 8 | klyro-chart' \\
                        'Use --ascii for fonts that do not render Braille.'
                }
                
                width=30
                ascii=0
                demo=0
                while (( $# )); do
                    case "$1" in
                        --help|-h) usage; exit 0 ;;
                        --ascii) ascii=1 ;;
                        --demo) demo=1 ;;
                        --width)
                            if (( $# < 2 )) || [[ ! "$2" =~ ^([89]|[1-5][0-9]|60)$ ]]; then
                                printf '%s\\n' 'klyro-chart: width must be 8 through 60.' >&2
                                exit 2
                            fi
                            width="$2"
                            shift
                            ;;
                        *) usage >&2; exit 2 ;;
                    esac
                    shift
                done
                
                if (( !demo )) && [[ -t 0 ]]; then
                    usage >&2
                    exit 2
                fi
                
                chart_input() {
                    if (( demo )); then
                        printf '%s\\n' 0 1 4 10 14 12 11 8 4 7 11 16 15 13 10 8 5 3 1
                    else
                        command head -c 8193
                    fi
                }
                
                chart_input | command awk -v ascii="$ascii" -v limit="$width" '
                BEGIN {
                    rows = 5
                    xstep = ascii ? 1 : 2
                    ystep = ascii ? 1 : 4
                    bit[0,0]=1; bit[0,1]=2; bit[0,2]=4; bit[0,3]=64
                    bit[1,0]=8; bit[1,1]=16; bit[1,2]=32; bit[1,3]=128
                }
                {
                    bytes += length($0) + 1
                    if (bytes > 8192) { bad = 1; exit }
                    for (i=1; i<=NF; i++) {
                        if (n >= 256 || length($i) > 24 ||
                            $i !~ /^[+-]?([0-9]+([.][0-9]*)?|[.][0-9]+)$/) { bad = 1; exit }
                        v = $i + 0
                        if (v < -1e12 || v > 1e12) { bad = 1; exit }
                        values[n] = v
                        if (!n || v < lo) lo = v
                        if (!n || v > hi) hi = v
                        n++
                    }
                }
                END {
                    if (bad || !n) {
                        print "klyro-chart: expected 1 to 256 decimals within ±1e12 and 8 KiB." > "/dev/stderr"
                        exit 2
                    }
                    cols = int((n + xstep - 1) / xstep)
                    if (cols > limit) cols = limit
                    xmax = cols * xstep - 1
                    ymax = rows * ystep - 1
                    for (i=0; i<n; i++) {
                        x = n == 1 ? 0 : int(i * xmax / (n - 1) + 0.5)
                        y = hi == lo ? int(ymax / 2) : int((hi-values[i]) * ymax / (hi-lo) + 0.5)
                        dots[x,y] = 1
                    }
                    for (row=0; row<rows; row++) {
                        line = ""
                        for (col=0; col<cols; col++) {
                            if (ascii) line = line (dots[col,row] ? "*" : " ")
                            else {
                                mask = 0
                                for (dx=0; dx<2; dx++)
                                    for (dy=0; dy<4; dy++)
                                        if (dots[col*2+dx,row*4+dy]) mask += bit[dx,dy]
                                # U+2800 plus the dot mask; emit UTF-8 bytes under the C locale.
                                line = line (mask ? sprintf("%c%c%c", 226, 160+int(mask/64), 128+mask%64) : " ")
                            }
                        }
                        sub(/[ ]+$/, "", line)
                        print line
                    }
                    printf "samples: %d | min: %.12g | max: %.12g\\n", n, lo, hi
                }'
                """;
    }

    /** Leave the runtime usable if this optional helper cannot be installed. */
    public static boolean installHelper(File prefix) {
        if (prefix == null || !new File(prefix, "bin/awk").isFile() || !new File(prefix, "bin/head").isFile()) return false;
        try {
            KlyroShellHelperInstaller.install(prefix, "klyro-chart", "KLYRO_CHART_V1", helperScript());
            return true;
        } catch (IOException error) {
            return false;
        }
    }
}

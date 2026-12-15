
package com.kashish.bank;

import com.kashish.bank.benchmark.BenchmarkRunner;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {

        if (args.length > 0 && "benchmark".equalsIgnoreCase(args[0])) {

            String[] benchmarkArgs = java.util.Arrays.copyOfRange(
                    args, 1, args.length
            );

            BenchmarkRunner.main(benchmarkArgs);
            return;
        }

        System.out.println("Multi-Threaded Banking Transaction Processing System");
        System.out.println("Use the TransactionProcessor API to submit transactions.");
        System.out.println(
                "Run benchmark: mvn exec:java -Dexec.args=\"benchmark 50000 20\""
        );
    }
}

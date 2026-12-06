import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public class ListBenchmark {

    private static final int[] SAMPLE_SIZES = {10_000, 50_000, 100_000, 300_000, 500_000};
    private static final int TRIALS = 10;
    private static final int BATCH_OPS = 100; // Operations per trial to avoid timer noise
    private static long blackhole = 0;        // Prevents JVM JIT dead-code elimination

    // Adapter to run Java's built-in Lists through the same CustomList interface
    static class JavaListAdapter<T> implements CustomList<T> {
        private final List<T> list;

        JavaListAdapter(List<T> list) {
            this.list = list;
        }

        @Override public void add(T element) { list.add(element); }
        @Override public void add(int index, T element) { list.add(index, element); }
        @Override public T get(int index) { return list.get(index); }
        @Override public T remove(int index) { return list.remove(index); }
        @Override public int size() { return list.size(); }
        @Override public void clear() { list.clear(); }
        @Override public Iterator<T> iterator() { return list.iterator(); }
    }

    public static void main(String[] args) {
        System.out.println("Warming up JVM...");
        runSuiteForType("Warmup", () -> generateIntegers(1_000), 1_000, false, null);

        try (PrintWriter csv = new PrintWriter(new FileWriter("benchmark_results.csv"))) {
            csv.println("DataType,Size,ListType,Traversal_ns,RandomGet_ns,InsertBegin_ns,InsertMid_ns,InsertEnd_ns,DeleteBegin_ns,DeleteMid_ns,DeleteEnd_ns");

            System.out.println("\n=== BENCHMARKING DATA TYPE: Integer ===");
            runSuiteForType("Integer", () -> generateIntegers(500_000), 500_000, true, csv);

            System.out.println("\n=== BENCHMARKING DATA TYPE: Double ===");
            runSuiteForType("Double", () -> generateDoubles(500_000), 500_000, true, csv);

            System.out.println("\nDone! Results saved to benchmark_results.csv (checksum: " + blackhole + ")");
        } catch (IOException e) {
            System.err.println("Error writing CSV file: " + e.getMessage());
        }
    }

    private static <T> void runSuiteForType(String typeName, Supplier<T[]> poolSupplier, int maxPoolSize, boolean record, PrintWriter csv) {
        T[] dataPool = poolSupplier.get();
        int[] sizes = record ? SAMPLE_SIZES : new int[]{1_000};

        if (record) {
            System.out.printf("%-8s | %-16s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s | %-12s%n",
                    "N", "List Type", "Traverse(ns)", "RandGet(ns)", "InsBeg(ns)", "InsMid(ns)", "InsEnd(ns)", "DelBeg(ns)", "DelMid(ns)", "DelEnd(ns)");
            System.out.println("-".repeat(145));
        }

        for (int n : sizes) {
            benchmarkStructure(typeName, "MyArrayList", MyArrayList::new, dataPool, n, record, csv);
            benchmarkStructure(typeName, "MyLinkedList", MyLinkedList::new, dataPool, n, record, csv);
            benchmarkStructure(typeName, "JavaArrayList", () -> new JavaListAdapter<>(new ArrayList<>()), dataPool, n, record, csv);
            benchmarkStructure(typeName, "JavaLinkedList", () -> new JavaListAdapter<>(new LinkedList<>()), dataPool, n, record, csv);
        }
    }

    private static <T> void benchmarkStructure(
            String typeName,
            String listName,
            Supplier<CustomList<T>> listFactory,
            T[] pool,
            int n,
            boolean record,
            PrintWriter csv) {

        long totalTraverse = 0;
        long totalRandomGet = 0;
        long totalInsBeg = 0, totalInsMid = 0, totalInsEnd = 0;
        long totalDelBeg = 0, totalDelMid = 0, totalDelEnd = 0;

        Random rand = new Random(42);
        int[] randomIndices = new int[BATCH_OPS];
        for (int i = 0; i < BATCH_OPS; i++) {
            randomIndices[i] = rand.nextInt(n);
        }

        int trialsToRun = record ? TRIALS : 2;

        for (int t = 0; t < trialsToRun; t++) {
            // 1. Sequential Traversal (full pass over N elements)
            CustomList<T> list = buildPopulatedList(listFactory, pool, n);
            long start = System.nanoTime();
            for (T item : list) {
                blackhole += item.hashCode();
            }
            totalTraverse += (System.nanoTime() - start);

            // 2. Random Access (average per single get)
            start = System.nanoTime();
            for (int idx : randomIndices) {
                blackhole += list.get(idx).hashCode();
            }
            totalRandomGet += (System.nanoTime() - start) / BATCH_OPS;

            // 3. Insert at Beginning (average per single insert)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                list.add(0, pool[i]);
            }
            totalInsBeg += (System.nanoTime() - start) / BATCH_OPS;

            // 4. Insert at Middle (average per single insert)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                list.add(list.size() / 2, pool[i]);
            }
            totalInsMid += (System.nanoTime() - start) / BATCH_OPS;

            // 5. Insert at End (average per single insert)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                list.add(pool[i]);
            }
            totalInsEnd += (System.nanoTime() - start) / BATCH_OPS;

            // 6. Delete at Beginning (average per single delete)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                blackhole += list.remove(0).hashCode();
            }
            totalDelBeg += (System.nanoTime() - start) / BATCH_OPS;

            // 7. Delete at Middle (average per single delete)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                blackhole += list.remove(list.size() / 2).hashCode();
            }
            totalDelMid += (System.nanoTime() - start) / BATCH_OPS;

            // 8. Delete at End (average per single delete)
            list = buildPopulatedList(listFactory, pool, n);
            start = System.nanoTime();
            for (int i = 0; i < BATCH_OPS; i++) {
                blackhole += list.remove(list.size() - 1).hashCode();
            }
            totalDelEnd += (System.nanoTime() - start) / BATCH_OPS;
        }

        if (record) {
            long avgTraverse = totalTraverse / TRIALS;
            long avgRandomGet = totalRandomGet / TRIALS;
            long avgInsBeg = totalInsBeg / TRIALS;
            long avgInsMid = totalInsMid / TRIALS;
            long avgInsEnd = totalInsEnd / TRIALS;
            long avgDelBeg = totalDelBeg / TRIALS;
            long avgDelMid = totalDelMid / TRIALS;
            long avgDelEnd = totalDelEnd / TRIALS;

            System.out.printf("%-8d | %-16s | %-12d | %-12d | %-12d | %-12d | %-12d | %-12d | %-12d | %-12d%n",
                    n, listName, avgTraverse, avgRandomGet, avgInsBeg, avgInsMid, avgInsEnd, avgDelBeg, avgDelMid, avgDelEnd);

            csv.printf("%s,%d,%s,%d,%d,%d,%d,%d,%d,%d,%d%n",
                    typeName, n, listName, avgTraverse, avgRandomGet, avgInsBeg, avgInsMid, avgInsEnd, avgDelBeg, avgDelMid, avgDelEnd);
        }
    }

    private static <T> CustomList<T> buildPopulatedList(Supplier<CustomList<T>> factory, T[] pool, int n) {
        CustomList<T> list = factory.get();
        for (int i = 0; i < n; i++) {
            list.add(pool[i]);
        }
        return list;
    }

    private static Integer[] generateIntegers(int count) {
        Random rand = new Random(42);
        Integer[] arr = new Integer[count];
        for (int i = 0; i < count; i++) {
            arr[i] = rand.nextInt(1_000_000);
        }
        return arr;
    }

    private static Double[] generateDoubles(int count) {
        Random rand = new Random(42);
        Double[] arr = new Double[count];
        for (int i = 0; i < count; i++) {
            arr[i] = 0.99 + (100.00 - 0.99) * rand.nextDouble();
        }
        return arr;
    }
}

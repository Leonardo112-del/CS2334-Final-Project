# CS 2334 Final Project: Empirical Comparison of ArrayList vs. LinkedList

An empirical and theoretical investigation answering: *"Under which circumstances is an ArrayList or a LinkedList more efficient in practice?"*

## Overview
This repository benchmarks four generic list implementations across two object types (`Integer` and `Double`) and five input sizes (`10,000` to `500,000` elements), averaging 10 trials per operation using `System.nanoTime()`:
1. **`MyArrayList<T>`** — Custom generic dynamic array with $2\times$ resizing.
2. **`MyLinkedList<T>`** — Custom generic singly linked list with `head` and `tail` pointers.
3. **`java.util.ArrayList`** — Standard library dynamic array ($1.5\times$ growth, native `System.arraycopy`).
4. **`java.util.LinkedList`** — Standard library doubly linked list.

## Repository Structure
- `src/CustomList.java` — Shared generic interface implemented by all tested structures.
- `src/MyArrayList.java` — Custom generic dynamic array implementation.
- `src/MyLinkedList.java` — Custom generic singly linked list implementation.
- `src/ListBenchmark.java` — Automated benchmarking driver with JVM warmup and CSV export.
- `benchmark_results.csv` — Raw averaged nanosecond timings across all operations.

## How to Compile & Run
```bash
javac -d bin src/*.java
java -cp bin ListBenchmark

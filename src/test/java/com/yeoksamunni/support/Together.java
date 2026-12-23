package com.yeoksamunni.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

// 스레드가 모두 준비되면 같은 일을 한꺼번에 함
public final class Together {

    private Together() {
    }

    public static <T> List<T> run(int threads, Callable<T> action) throws Exception {
        CyclicBarrier ready = new CyclicBarrier(threads);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<T>> futures = pool.invokeAll(IntStream.range(0, threads)
                    .<Callable<T>>mapToObj(i -> () -> {
                        ready.await();
                        return action.call();
                    }).toList());
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) results.add(future.get());
            return results;
        }
    }
}

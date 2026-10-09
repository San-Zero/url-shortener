package com.urlshortener.backend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

/**
 * 驗 AsyncConfig.mdcTaskDecorator 的邏輯（P3-04 Step 4）：@Async 任務在 worker 執行緒上也帶得到 request 的 MDC。
 *
 * <p>MDC 是 ThreadLocal，不會跟著任務換執行緒；pool 的執行緒又會被重用，沒清乾淨就會把上一個 request 的值帶給下一個。
 * 這裡直接呼叫 decorate，只驗邏輯；Boot 有沒有真的把它套到 executor 上，由 AsyncExecutorConfigIntegrationTest 驗。
 */
public class AsyncConfigTest {

    private final TaskDecorator decorator = new AsyncConfig().mdcTaskDecorator();
    // 單一執行緒：清空測試要在「同一條」執行緒上，檢查前一個任務有沒有留下 MDC
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @AfterEach
    void tearDown() {
        worker.shutdownNow();
        MDC.clear();
    }

    /**
     * worker 看到的是 decorate（= submit）那一刻呼叫端的 MDC，不是任務真正執行時的值。
     * 守住「快照要在外層 lambda 拍」：搬進內層就變成在 worker 執行緒上讀 MDC，讀到的是 worker 自己的（空的）。
     */
    @Test
    void decorate_shouldSnapshotCallerMdcAtSubmitTime()
            throws ExecutionException, InterruptedException, TimeoutException {
        MDC.put("requestId", "123");
        AtomicReference<String> seen = new AtomicReference<>();
        Runnable decorated = decorator.decorate(() -> {
            seen.set(MDC.get("requestId"));
        });

        MDC.put("requestId", "changed-after-submit"); // 快照必須是 decorate 那一刻的值

        worker.submit(decorated).get(5, TimeUnit.SECONDS); // get：等它跑完並把例外傳回來；加 timeout 避免卡死

        assertThat(seen.get()).isEqualTo("123");
    }

    /**
     * 任務跑完要清空 worker 的 MDC，否則 pool 重用這條執行緒時，下一個任務會帶著上一個 request 的值。
     * 清空發生在 task.run() 之後的 finally，任務裡看不到，所以在同一條執行緒的「下一個」（沒 decorate 的）任務裡檢查。
     */
    @Test
    void decorate_shouldClearMdcAfterRun() throws ExecutionException, InterruptedException, TimeoutException {
        MDC.put("requestId", "123"); // 讓worker上有資料可以清除

        worker.submit(decorator.decorate(() -> {})).get(5, TimeUnit.SECONDS);
        Map<String, String> leftover = worker.submit(MDC::getCopyOfContextMap).get(5, TimeUnit.SECONDS);

        assertThat(leftover).isNullOrEmpty();
    }
}

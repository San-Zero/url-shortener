package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.SQLException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 驗「@Async 用的 executor 真的套用了 application.yaml 與 AsyncConfig 的設定」（P3-01 Step 4）。
 *
 * <p>為什麼需要這個測試：設定寫錯時 Spring Boot 不會報錯，只會安靜地退回預設值（core 8、max 與 queue 都是 Integer.MAX_VALUE、AbortPolicy）。
 * 下面任何一種情況發生，「有上限的 queue + 固定執行緒 + 丟棄並計數」的保護就全部消失，其他測試照樣全綠：
 *
 * <ul>
 *   <li>task: 縮排跑出 spring: 之外（P2.5-02 的 logging: 就是這樣整段失效）
 *   <li>key 打錯字（例如 queue-capasity）
 *   <li>AsyncConfig 裡 customizer 的 @Bean 被刪掉
 * </ul>
 *
 * <p>為什麼是 integration test：「YAML 綁定到 executor」只發生在真正的 Spring Boot 啟動流程裡， 單元測試 new 出來的 executor 證明不了這件事。
 *
 * <p>驗「規則」不驗「數值」：實際的數字（core 4、queue 50000）與推算理由寫在 application.yaml。 這裡只斷言不管怎麼調整都必須成立的關係 ——
 * 之後依負載重新調整數字，只要還符合規則，這個測試就不必跟著改；違反規則時才會紅燈。
 *
 * <p>紅燈實驗（改完應該變紅，確認後改回來；沒看過它變紅的測試，不知道它有沒有在守東西）：
 *
 * <ol>
 *   <li>把 YAML 的 task: 整段移出 spring: → 退回預設值 → core / max / queue 三條規則全部變紅
 *   <li>把 AsyncConfig 裡 customizer 的 @Bean 註解掉 → 最後一條（rejection handler）變紅
 * </ol>
 */
public class AsyncExecutorConfigIntegrationTest extends IntegrationTestBase {

    // Boot 依照 spring.task.execution.* 自動建立的 executor（bean 名稱 applicationTaskExecutor），@Async 預設就用它。
    // 依型別注入：context 裡只有這一個 ThreadPoolTaskExecutor，所以欄位名稱不必等於 bean 名稱
    @Autowired
    ThreadPoolTaskExecutor appTaskExecutor;

    // 用來取得 Hikari 連線池的實際上限，和 executor 的執行緒數比對
    @Autowired
    DataSource dataSource;

    @Autowired
    MeterRegistry meterRegistry;

    @Test
    void appTaskExecutor_shouldUseFixedPoolBoundedQueueAndCustomRejection() throws SQLException {
        // unwrap 而不是 (HikariDataSource) 強制轉型：DataSource 將來若被監控工具包一層 proxy，
        // 強制轉型會丟 ClassCastException；unwrap 是 JDBC 標準的「拆包」方法（會丟 checked SQLException）
        HikariDataSource hikariDataSource = dataSource.unwrap(HikariDataSource.class);

        // 規則 1（政策）：非關鍵的點擊寫入，最多只能用「少於一半」的 DB 連線，多數連線留給 redirect 與建立短網址。
        //   每條執行緒在 INSERT 時各佔一條連線 → 執行緒數 = 點擊寫入最多佔用的連線數。
        //   拿 Hikari 的實際設定來比 → 調整任一邊（core-size 或 hikari.maximum-pool-size）都會被檢查到。
        //   注意整數除法：10 / 2 = 5，isLessThan(5) → core 最多 4
        assertThat(appTaskExecutor.getCorePoolSize()).isLessThan(hikariDataSource.getMaximumPoolSize() / 2);

        // 規則 2：max 必須 = core（固定數量的執行緒）。
        // ⚠️ queue 有上限後，queue 滿會走到「執行緒數 < max → 開新執行緒」那一步；
        //    max 若是預設的 Integer.MAX_VALUE → 每個新任務開一條執行緒 → 搶光 DB 連線、撞作業系統執行緒上限，
        //    而且永遠走不到 rejection handler（丟棄計數一直是 0）。queue 與 max 兩個上限必須同時存在
        assertThat(appTaskExecutor.getMaxPoolSize()).isEqualTo(appTaskExecutor.getCorePoolSize());

        // 規則 3：queue 必須有上限，而且落在記憶體預算內。
        //   下限 1：queue = 0 等於完全不緩衝，4 條執行緒一忙就開始丟資料。
        //   上限 100,000 是「預算」不是「調整值」：每筆點擊約 0.5 KB → 最多約 50 MB。
        //   不寫 isNotEqualTo(Integer.MAX_VALUE)：那只排除一個值，MAX_VALUE - 1 與 0 都會通過。
        //   queue 的角色：吸收幾秒的卡頓；更久的故障就讓它滿出來，交給 rejection handler 丟棄並計數
        assertThat(appTaskExecutor.getQueueCapacity()).isBetween(1, 100_000);

        // ⚠️ 靈魂：證明 AsyncConfig 的 customizer 有套用 → handler 不再是預設的 AbortPolicy。
        //    （AbortPolicy 會在 request 執行緒上丟 TaskRejectedException → redirect 回 500）
        //
        //    ThreadPoolExecutor 必須是 java.util.concurrent 的：Spring 的 ThreadPoolTaskExecutor 包的是 JDK 版本。
        //    classpath 上還有同名的 Tomcat 版（org.apache.tomcat.util.threads）與 Netty 版（io.netty.util.concurrent），
        //    import 到它們時 isNotInstanceOf 會「永遠成立」—— customizer 被刪掉也照樣綠燈。
        //    也不能寫 isNotInstanceOf(RejectedExecutionHandler.class)：所有 handler 都實作這個 interface → 永遠紅燈。
        //
        //    為什麼不直接斷言「是我寫的 handler」：它是 lambda，型別是執行期產生的 AsyncConfig$$Lambda/0x...，
        //    測試裡沒有類別可以比對。想要精確斷言，就把它改成具名類別（例如 CountingDiscardPolicy）
        assertThat(appTaskExecutor.getThreadPoolExecutor().getRejectedExecutionHandler())
                .isNotInstanceOf(ThreadPoolExecutor.AbortPolicy.class);
    }

    /**
     * 驗 Boot 真的把 mdcTaskDecorator 套到 @Async 用的 executor 上（AsyncConfigTest 只驗 decorator 本身的邏輯）。
     * Boot 只在 TaskDecorator bean 唯一時才套用；哪天多了第二個 TaskDecorator bean，MDC 傳遞會靜默失效，只有這條會紅。
     */
    @Test
    void appTaskExecutor_shouldPropagateCallerMdcToWorkerThread()
            throws ExecutionException, InterruptedException, TimeoutException {
        MDC.put("requestId", "abc"); // 模擬 RequestIdFilter 在 request 執行緒上放的值
        try {
            // submit 也會經過 ThreadPoolTaskExecutor 覆寫的 execute → decorate
            String seen = appTaskExecutor.submit(() -> MDC.get("requestId")).get(5, TimeUnit.SECONDS);
            assertThat(seen).isEqualTo("abc");
        } finally {
            MDC.clear(); // MDC綁在JUnit的測試執行緒上，後續測試會重用這條執行緒
        }
    }

    @Test
    void rejectedTask_shouldBeCountedInMetric() {
        ThreadPoolExecutor pool = appTaskExecutor.getThreadPoolExecutor();
        double before =
                meterRegistry.get("async.tasks.rejected").functionCounter().count();

        pool.getRejectedExecutionHandler().rejectedExecution(() -> {}, pool);

        assertThat(meterRegistry.get("async.tasks.rejected").functionCounter().count())
                .isEqualTo(before + 1);
    }
}

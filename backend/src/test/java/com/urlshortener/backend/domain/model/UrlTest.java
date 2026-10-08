package com.urlshortener.backend.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class UrlTest {

    /**
     * 驗 Url.isOwnedBy —— 「這條連結是不是你的」的唯一判斷處（AnalyticsService 用它擋統計；P4 dashboard、P4-04 停用連結也會重用）。
     *
     * <p>規則是預設拒絕（fail closed）：只有「兩邊都有值、而且相等」才是擁有者；任一邊是 null = 無法證明 = 不是。
     *
     * <p>null 的各種組合放在 domain 這裡測：純 Java、不用 mock，五種組合一次列完。AnalyticsServiceTest 只測 service 有沒有把它接對。
     *
     * <p>紅燈實驗（已做過）：把實作改成看起來更簡潔的 {@code Objects.equals(this.userId, userId)} → 只有 (null, null) 那一列紅，其他四列照樣綠。
     * 所以那一列是整組裡最重要的一列 —— 少了它，這個改動會悄悄通過。
     */
    @ParameterizedTest
    // textBlock 裡以 # 開頭的行是註解；空白欄位會轉成 null（只對 Long 這類包裝型別有效，boolean 欄位不能留空）
    @CsvSource(textBlock = """
            # url.userId, 傳入的 userId, 預期
            # 擁有者本人：唯一放行的情況
            10, 10, true
            # 別人的連結
            10, 20, false
            # 連結沒有擁有者（users 刪帳號時 ON DELETE SET NULL 會造成）：null 不代表「大家都能看」
              , 10, false
            # 請求者沒有 id（例如帳號已刪除、呼叫端傳了 null）
            10,   , false
            # ⚠️ 最重要的一列：兩邊都是 null。Objects.equals(null, null) 是 true —— 若實作改成 Objects.equals，
            #    「帳號已刪除的請求者」就會被判定成「沒有擁有者的連結」的擁有者。
            #    今天 AnalyticsService 用 orElseThrow 擋住了 null 請求者，但每一層都要自己正確（縱深防禦）：
            #    哪天有人照抄 UrlService.generateShortUrl 的 .map(User::getId).orElse(null)，只剩這一列守著
              ,   , false
            """)
    void isOwnedBy_shouldBeTrueOnlyWhenBothIdsPresentAndEqual(Long thisUserId, Long inputUserId, boolean expected) {
        Url url = Url.builder().userId(thisUserId).build();
        boolean result = url.isOwnedBy(inputUserId);
        assertThat(result).isEqualTo(expected);
    }
}

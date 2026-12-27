package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.UrlStatsResponse;
import com.urlshortener.backend.application.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/urls")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @ResponseStatus(HttpStatus.OK) // 執行期本來就是 200；有 @ApiResponse 時不寫，springdoc 會把 200 從文件拿掉
    @ApiResponse(
            responseCode = "403",
            description = "不是這個短網址的擁有者",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "404",
            description = "短網址不存在",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "429",
            description = "這個帳號查統計太頻繁（about:blank，帶 Retry-After 秒數）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "503",
            description = "全站同時查統計的請求太多，和這個帳號的額度無關（/problems/stats-busy，沒有 Retry-After）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Operation(summary = "取得短網址統計資料", description = "點擊紀錄採 best-effort 非同步寫入；每日統計 bucket 以 UTC 切分，範圍為包含今天在內的最近 7 天。")
    @GetMapping("/{code}/stats")
    public UrlStatsResponse getUrlStats(@PathVariable String code, Principal principal) {
        String email = principal.getName();

        return analyticsService.getUrlStats(code, email);
    }
}

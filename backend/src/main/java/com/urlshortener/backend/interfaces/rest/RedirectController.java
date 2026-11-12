package com.urlshortener.backend.interfaces.rest;

import com.google.common.net.InetAddresses;
import com.urlshortener.backend.application.service.ClickService;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.domain.model.RedirectTarget;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.ZonedDateTime;
import java.util.Arrays;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/")
public class RedirectController {

    private static final int MAX_USER_AGENT_LENGTH = 512;

    private final UrlService urlService;
    private final ClickService clickService;

    public RedirectController(UrlService urlService, ClickService clickService) {
        this.urlService = urlService;
        this.clickService = clickService;
    }

    @ApiResponse(
            responseCode = "302",
            description = "轉址到原始網址",
            headers =
                    @Header(name = "Location", description = "原始網址", schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(
            responseCode = "410",
            description = "短網址已過期或已停用",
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
    @Operation(
            summary = "短網址轉址",
            description = "瀏覽器會自動跟隨 302，Swagger UI 的 Try it out 因此顯示 Failed to fetch；請用 `curl -i` 驗證。")
    @SecurityRequirements // 空的 = 排除全域的 bearer 要求（這個 endpoint 公開）
    @GetMapping("/{shortCode:" + "${app.short-code.pattern}" + "}")
    public ResponseEntity<Void> redirectToOriginal(@PathVariable String shortCode, HttpServletRequest request) {
        ZonedDateTime clickedAt = ZonedDateTime.now();

        RedirectTarget redirectTarget = urlService
                .resolveForRedirect(shortCode)
                .orElseThrow(() -> new UrlNotFoundException("Short code not found: " + shortCode));

        // 302 的 Location header 必須是合法的 URI，合法的才寫入 ClickEvent
        URI location = URI.create(redirectTarget.originalUrl());

        clickService.record(
                redirectTarget.id(),
                clickedAt,
                maskIp(request.getRemoteAddr()),
                truncateUserAgent(request.getHeader("User-Agent")));

        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }

    static String truncateUserAgent(String userAgent) {
        if (userAgent == null || userAgent.length() <= MAX_USER_AGENT_LENGTH) {
            return userAgent;
        }
        return userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }

    // 遮成 /24、/48，只夠查國家
    static String maskIp(String remoteAddr) {
        try {
            InetAddress address = InetAddresses.forString(remoteAddr);

            // IPv4-mapped 也會解析成 Inet4Address；被當成 IPv6 遮的話，全部會變成 "::"
            int keepBytes = address instanceof Inet4Address ? 3 : 6; // /24 : /48
            byte[] bytes = address.getAddress();
            Arrays.fill(bytes, keepBytes, bytes.length, (byte) 0);

            return InetAddresses.toAddrString(InetAddress.getByAddress(bytes));
        } catch (IllegalArgumentException | UnknownHostException e) {
            // 不記 IP，也不擋 redirect：存原始值違反隱私決策，丟例外會讓訪客因為統計功能打不開連結
            return null;
        }
    }
}

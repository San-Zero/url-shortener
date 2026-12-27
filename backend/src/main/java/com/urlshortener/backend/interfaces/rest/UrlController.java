package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.application.dto.CreateUrlRequest;
import com.urlshortener.backend.application.dto.CreateUrlResponse;
import com.urlshortener.backend.application.dto.UrlListResponse;
import com.urlshortener.backend.application.service.UrlService;
import com.urlshortener.backend.domain.model.PageQuery;
import com.urlshortener.backend.domain.model.SortDirection;
import com.urlshortener.backend.domain.model.SortField;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/urls")
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "建立短網址",
            description = "登入可有可無。不帶 Authorization 是匿名建立：要伺服器打開 app.anonymous-links.enabled，"
                    + "連結最長存活 24 小時（expiresAt 送得更晚會被縮短），不能用 customAlias。")
    @ApiResponse(
            responseCode = "401",
            description = "沒有有效的身分，都帶 WWW-Authenticate: Bearer：Authorization 的 token 無效或過期、"
                    + "匿名建立沒有打開（about:blank）；匿名送了 customAlias（/problems/login-required）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "429",
            description = "建立太頻繁：同一個來源超過限流（about:blank，帶 Retry-After 秒數）；"
                    + "帳號 24 小時內的建立數量到達上限（/problems/daily-link-limit-reached，帶 Retry-After 秒數）；"
                    + "全站的匿名額度用完（/problems/anonymous-quota-exhausted，沒有 Retry-After，登入後建立不受影響）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @ApiResponse(
            responseCode = "400",
            description = "請求無效，以 type 區分：/problems/validation-error（欄位驗證失敗，見 errors）、"
                    + "/problems/invalid-alias（別名是保留字）、/problems/unreadable-body（body 缺少或無法解析）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "409",
            description = "自訂別名已存在",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @PostMapping
    public CreateUrlResponse createShortUrl(@Valid @RequestBody CreateUrlRequest request, Principal principal) {
        String email = principal == null ? null : principal.getName();

        return urlService.generateShortUrl(request, email);
    }

    @ResponseStatus(HttpStatus.OK) // 執行期本來就是 200；有 @ApiResponse 時不寫，springdoc 會把 200 從文件拿掉
    @Operation(summary = "列出自己的短網址", description = "分頁，含停用與過期的連結。sort、direction 不分大小寫；超過最後一頁回 200 和空的 items。")
    @ApiResponse(
            responseCode = "400",
            description = "參數不合法（/problems/validation-error，見 errors）：page < 0、size 不在 1–100、"
                    + "型別錯誤、sort 或 direction 不在允許的值裡",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ValidationProblemSchema.class)))
    @ApiResponse(
            responseCode = "429",
            description = "這個帳號管理連結太頻繁：列表和停用合用一份額度（about:blank，帶 Retry-After 秒數）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @GetMapping
    public UrlListResponse listUrls(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "created") SortField sort,
            @RequestParam(defaultValue = "desc") SortDirection direction,
            Principal principal) {
        PageQuery query = new PageQuery(page, size, sort, direction);
        return urlService.listUrls(principal.getName(), query);
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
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
            description = "這個帳號管理連結太頻繁：列表和停用合用一份額度（about:blank，帶 Retry-After 秒數）",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemSchema.class)))
    @Operation(summary = "停用短網址", description = "軟刪除：連結改回 410，code 不會再分配給別人；重複停用也回 204。")
    @DeleteMapping("/{code}")
    public void deactivate(@PathVariable String code, Principal principal) {
        urlService.deactivate(code, principal.getName());
    }
}

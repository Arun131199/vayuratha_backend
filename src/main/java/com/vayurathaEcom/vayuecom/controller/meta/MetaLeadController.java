package com.vayurathaEcom.vayuecom.controller.meta;

import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.enitity.meta.MetaConfig;
import com.vayurathaEcom.vayuecom.enitity.meta.MetaForm;
import com.vayurathaEcom.vayuecom.enums.LeadType;
import com.vayurathaEcom.vayuecom.enums.meta.MetaLeadStatus;
import com.vayurathaEcom.vayuecom.repository.meta.MetaFormRepository;
import com.vayurathaEcom.vayuecom.service.meta.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** Dashboard > Meta Leads. SecurityConfig: META_LEAD_* for the leads, META_CONFIG_* for the configuration. */
@RestController
@RequestMapping("/api/v1/admin/meta")
@RequiredArgsConstructor
public class MetaLeadController {

    private final MetaLeadService leads;
    private final MetaSyncService sync;
    private final LeadShareService share;
    private final MetaFormRepository forms;

    /** The token itself is never in here. */
    public record ConfigView(String pageId, String pageName, String adAccountId, boolean connected, Instant lastCheckedAt, Integer lastNewLeads,
                             String lastError, List<MetaForm> forms, LeadShareService.Settings share) {}

    public record ConnectRequest(String pageId, String adAccountId, String token) {}

    public record FormsRequest(Set<String> enabled) {}

    public record ShareRequest(boolean on, int remindHours, Map<Long, Boolean> members, Set<LeadType> types) {}

    public record StatusRequest(MetaLeadStatus status) {}

    @GetMapping("/leads")
    public ApiResponseDto<MetaLeadService.Page> list(
            @RequestParam(required = false) String search, @RequestParam(required = false) String adId, @RequestParam(required = false) MetaLeadStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return ok("Meta leads", leads.find(new MetaLeadService.Filter(search, adId, status, from, to), page, size));
    }

    @GetMapping("/leads/ads")
    public ApiResponseDto<MetaLeadService.AdReport> ads(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ok("Ad-wise leads", leads.adReport(from, to));
    }

    @GetMapping("/leads/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search, @RequestParam(required = false) String adId, @RequestParam(required = false) MetaLeadStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=meta_leads.xlsx")
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .body(leads.excel(new MetaLeadService.Filter(search, adId, status, from, to)));
    }

    @PatchMapping("/leads/{id}/status")
    public ApiResponseDto<MetaLeadService.Item> status(@PathVariable Long id, @RequestBody StatusRequest body) {
        return ok("Status saved", leads.setStatus(id, body.status()));
    }

    @DeleteMapping("/leads/{id}")
    public ApiResponseDto<Void> delete(@PathVariable Long id) {
        leads.delete(id);
        return ok("Lead deleted", null);
    }

    @GetMapping("/config")
    public ApiResponseDto<ConfigView> config() {
        return ok("Meta configuration", view());
    }

    @PutMapping("/config")
    public ApiResponseDto<ConfigView> connect(@RequestBody ConnectRequest body) {
        sync.connect(body.pageId(), body.adAccountId(), body.token());
        return ok("Connected", view());
    }

    @DeleteMapping("/config")
    public ApiResponseDto<ConfigView> disconnect() {
        sync.disconnect();
        return ok("Disconnected", view());
    }

    @PutMapping("/config/forms")
    public ApiResponseDto<ConfigView> forms(@RequestBody FormsRequest body) {
        sync.enableForms(body.enabled() == null ? Set.of() : body.enabled());
        return ok("Forms saved", view());
    }

    @PutMapping("/config/share")
    public ApiResponseDto<ConfigView> share(@RequestBody ShareRequest body) {
        share.save(body.on(), body.remindHours(), body.members() == null ? Map.of() : body.members(), body.types() == null ? Set.of() : body.types());
        return ok("Auto-assign saved", view());
    }

    @PostMapping("/config/check")
    public ApiResponseDto<ConfigView> check() {
        sync.sync();
        return ok("Checked", view());
    }

    private ConfigView view() {
        MetaConfig c = sync.config();
        return new ConfigView(c.getPageId(), c.getPageName(), c.getAdAccountId(), c.getAccessTokenCipher() != null,
                c.getLastCheckedAt() == null ? null : c.getLastCheckedAt().atZone(ZoneId.systemDefault()).toInstant(), c.getLastNewLeads(), c.getLastError(),
                forms.findAllByOrderByName(), share.settings());
    }

    private static <T> ApiResponseDto<T> ok(String message, T data) {
        return ApiResponseDto.<T>builder().success(true).statusCode(200).message(message).data(data).build();
    }
}

package com.vayurathaEcom.vayuecom.service.promo;

import com.google.cloud.storage.*;
import com.vayurathaEcom.vayuecom.enitity.promo.AppPromo;
import com.vayurathaEcom.vayuecom.repository.promo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Ads on the customer app's "Pilot is on the way" page. Pictures and videos are in the private bucket. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppPromoService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final long MB = 1024 * 1024;
    private static final long MAX_IMAGE = 5 * MB, MAX_VIDEO = 20 * MB;
    /** Longer than a customer keeps the page open: a video loops and asks for its link again. */
    private static final int LINK_HOURS = 6;

    private final AppPromoRepository promos;
    private final AppPromoViewRepository views;
    private final Storage storage;

    @Value("${gcp.storage.bucket-name}")
    private String bucket;

    public enum State { RUNNING, SCHEDULED, ENDED, OFF }

    public record Form(String title, String sponsor, String buttonText, AppPromo.Target target, String linkUrl, LocalDate startDate, LocalDate endDate) {}

    public record Item(Long id, String title, String sponsor, String buttonText, AppPromo.Target target, String linkUrl, boolean video, String mediaUrl,
                       LocalDate startDate, LocalDate endDate, boolean active, State state) {}

    public record ReportRow(Long id, String title, String sponsor, State state, long people, long views, long taps) {}

    /** What the app gets */
    public record AppAd(Long id, String title, String label, String buttonText, AppPromo.Target target, String linkUrl, boolean video, String mediaUrl) {}

    @Transactional(readOnly = true)
    public List<Item> list() {
        return promos.findAllByOrderByIdDesc().stream().map(this::item).toList();
    }

    @Transactional
    public Item create(Form form, MultipartFile file) {
        if (file == null || file.isEmpty()) throw bad("Choose a photo or a video");
        AppPromo p = AppPromo.builder().active(true).createdAt(Instant.now()).build();
        fill(p, form);
        upload(p, file);
        return item(promos.save(p));
    }

    @Transactional
    public Item update(Long id, Form form, MultipartFile file) {
        AppPromo p = load(id);
        fill(p, form);
        if (file != null && !file.isEmpty()) {
            String old = p.getMediaKey();
            upload(p, file);
            afterCommit(() -> remove(old));
        }
        return item(promos.save(p));
    }

    @Transactional
    public Item setActive(Long id, boolean active) {
        AppPromo p = load(id);
        p.setActive(active);
        return item(promos.save(p));
    }

    @Transactional
    public void delete(Long id) {
        AppPromo p = load(id);
        views.deleteFor(id);
        promos.delete(p);
        afterCommit(() -> remove(p.getMediaKey()));
    }

    @Transactional(readOnly = true)
    public List<ReportRow> report(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw bad("The start date must be before the end date");
        Map<Long, AppPromoViewRepository.Count> counts = views.count(from, to).stream()
                .collect(Collectors.toMap(AppPromoViewRepository.Count::getPromoId, c -> c));
        // an ad belongs in the list when it ran, or was seen, in these dates
        return promos.findAllByOrderByIdDesc().stream()
                .filter(p -> counts.containsKey(p.getId()) || !p.getStartDate().isAfter(to) && !p.getEndDate().isBefore(from))
                .map(p -> {
                    var c = counts.get(p.getId());
                    return new ReportRow(p.getId(), p.getTitle(), p.getSponsor(), state(p),
                            c == null ? 0 : c.getPeople(), c == null ? 0 : c.getViews(), c == null ? 0 : c.getTaps());
                }).toList();
    }

    /** Every running ad, mixed each time so that no sponsor is always first. Empty: the app shows no ad. */
    @Transactional(readOnly = true)
    public List<AppAd> forApp() {
        List<AppPromo> running = new ArrayList<>(promos.running(today()));
        Collections.shuffle(running);
        return running.stream().map(p -> new AppAd(p.getId(), p.getTitle(), p.getSponsor() == null ? "Vayuratha offer" : "Sponsored: " + p.getSponsor(),
                p.getButtonText(), AppPromo.Target.valueOf(p.getTarget()), p.getLinkUrl(), p.isVideo(), link(p.getMediaKey()))).toList();
    }

    @Transactional
    public void count(Long id, Long userId, boolean tap) {
        // deleted or switched off while the page was open: nothing to count
        AppPromo p = promos.findById(id).orElse(null);
        if (p == null || state(p) != State.RUNNING) return;
        views.add(id, userId, today(), tap ? 0 : 1, tap ? 1 : 0);
    }

    private void fill(AppPromo p, Form f) {
        p.setTitle(text(f.title(), "Title", 80, true));
        p.setSponsor(text(f.sponsor(), "Sponsor name", 80, false));
        p.setButtonText(text(f.buttonText(), "Button text", 20, true));
        if (f.target() == null) throw bad("Choose what opens on tap");
        p.setTarget(f.target().name());
        p.setLinkUrl(f.target() == AppPromo.Target.LINK ? webLink(f.linkUrl()) : null);
        if (f.startDate() == null || f.endDate() == null) throw bad("Choose the start and end date");
        if (f.startDate().isAfter(f.endDate())) throw bad("The start date must be before the end date");
        p.setStartDate(f.startDate());
        p.setEndDate(f.endDate());
    }

    private static String text(String value, String name, int max, boolean required) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() && required) throw bad(name + " is needed");
        if (v.length() > max) throw bad(name + " can have " + max + " letters at most");
        return v.isEmpty() ? null : v;
    }

    private static String webLink(String value) {
        String v = text(value, "Link", 500, true);
        try {
            URI uri = new URI(v);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) return v;
        } catch (java.net.URISyntaxException ignored) {
            // same message below
        }
        throw bad("The website link is not correct. It must start with https");
    }

    /** The type comes from the file itself, not from its name. */
    private void upload(AppPromo p, MultipartFile file) {
        byte[] b;
        try {
            b = file.getBytes();
        } catch (IOException e) {
            throw bad("The file could not be read. Please choose it again");
        }
        String type = typeOf(b);
        boolean video = "video/mp4".equals(type);
        if (video && !has(b, "avc1") && !has(b, "avc3"))
            throw bad("This video format does not play on every phone. Save it as MP4 (H.264) and upload again");
        if (b.length > (video ? MAX_VIDEO : MAX_IMAGE)) throw bad(video ? "The video can be 20 MB at most" : "The photo can be 5 MB at most");

        String key = "app-promos/" + UUID.randomUUID() + "." + type.substring(type.indexOf('/') + 1);
        try {
            storage.create(BlobInfo.newBuilder(BlobId.of(bucket, key)).setContentType(type).build(), b);
        } catch (StorageException e) {
            log.error("Ad upload to the bucket failed: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The file could not be uploaded. Please try again");
        }
        // the row was not saved after all: do not leave the file behind
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) remove(key);
            }
        });
        p.setMediaKey(key);
        p.setVideo(video);
    }

    private static String typeOf(byte[] b) {
        if (b.length > 12) {
            if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "image/jpeg";
            if ((b[0] & 0xFF) == 0x89 && ascii(b, 1, "PNG")) return "image/png";
            if (ascii(b, 0, "RIFF") && ascii(b, 8, "WEBP")) return "image/webp";
            if (ascii(b, 4, "ftyp") && !ascii(b, 8, "qt  ") && !ascii(b, 8, "hei") && !ascii(b, 8, "avif")) return "video/mp4";
        }
        throw bad("Only JPG, PNG, WEBP photos and MP4 videos can be used");
    }

    private static boolean ascii(byte[] b, int at, String word) {
        byte[] w = word.getBytes(StandardCharsets.US_ASCII);
        return Arrays.equals(b, at, at + w.length, w, 0, w.length);
    }

    private static boolean has(byte[] b, String word) {
        for (int i = 0; i <= b.length - word.length(); i++) if (b[i] == word.charAt(0) && ascii(b, i, word)) return true;
        return false;
    }

    private Item item(AppPromo p) {
        return new Item(p.getId(), p.getTitle(), p.getSponsor(), p.getButtonText(), AppPromo.Target.valueOf(p.getTarget()), p.getLinkUrl(), p.isVideo(),
                link(p.getMediaKey()), p.getStartDate(), p.getEndDate(), p.isActive(), state(p));
    }

    private static State state(AppPromo p) {
        LocalDate day = today();
        if (p.getEndDate().isBefore(day)) return State.ENDED;
        if (!p.isActive()) return State.OFF;
        return p.getStartDate().isAfter(day) ? State.SCHEDULED : State.RUNNING;
    }

    private String link(String key) {
        return storage.signUrl(BlobInfo.newBuilder(BlobId.of(bucket, key)).build(), LINK_HOURS, TimeUnit.HOURS, Storage.SignUrlOption.withV4Signature()).toString();
    }

    private void remove(String key) {
        try {
            storage.delete(BlobId.of(bucket, key));
        } catch (StorageException e) {
            log.warn("Old ad file {} could not be deleted: {}", key, e.getMessage());
        }
    }

    private static void afterCommit(Runnable work) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                work.run();
            }
        });
    }

    private AppPromo load(Long id) {
        return promos.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This ad was already deleted"));
    }

    private static LocalDate today() {
        return LocalDate.now(INDIA);
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

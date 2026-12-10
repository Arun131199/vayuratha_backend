package com.vayurathaEcom.vayuecom.service.pilot;

import com.vayurathaEcom.vayuecom.enums.pilots.ReviewerRole;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ReviewTagCatalog {
    private ReviewTagCatalog() {}
    enum Kind { SPRAYING, SURVEY, PHOTOGRAPHY, INSPECTION, CLEANING, DELIVERY, GENERAL }
    public record Options(List<String> positive, List<String> improve) {}
    static Kind kindOf(String serviceName, String category) {
        String s = ((serviceName == null ? "" : serviceName) + " " + (category == null ? "" : category)).toLowerCase(Locale.ROOT);
        if (has(s, "spray", "agri", "crop", "pesticide", "fertili", "farm", "seed")) return Kind.SPRAYING;
        if (has(s, "clean", "wash", "solar panel")) return Kind.CLEANING;
        if (has(s, "survey", "mapping", "map", "lidar", "gis", "land", "topograph")) return Kind.SURVEY;
        if (has(s, "photo", "video", "film", "cinema", "wedding", "event", "shoot", "media")) return Kind.PHOTOGRAPHY;
        if (has(s, "inspect", "tower", "thermal", "pipeline", "bridge", "roof")) return Kind.INSPECTION;
        if (has(s, "deliver", "logistic", "parcel", "payload")) return Kind.DELIVERY;
        return Kind.GENERAL;
    }

    public static Options options(String serviceName, String category, ReviewerRole reviewer) {
        Kind kind = kindOf(serviceName, category);
        return reviewer == ReviewerRole.CUSTOMER ? forPilot(kind) : forCustomer(kind);
    }

    private static Options forPilot(Kind kind) {
        List<String> good = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        switch (kind) {
            case SPRAYING -> {
                good.addAll(List.of("Clean spraying", "Even spray coverage", "Covered the whole field", "Comfortable spraying", "No chemical wastage", "No drift to nearby fields"));
                bad.addAll(List.of("Missed patches", "Uneven spraying", "Spray drift to nearby fields", "Too much chemical used", "Field not fully covered"));
            }
            case SURVEY -> {
                good.addAll(List.of("Accurate mapping", "Covered the full area", "High-resolution output", "Fast data delivery", "Clear report"));
                bad.addAll(List.of("Inaccurate data", "Area not fully covered", "Low-quality images", "Report delayed"));
            }
            case PHOTOGRAPHY -> {
                good.addAll(List.of("Stunning shots", "Smooth, stable video", "Creative angles", "Captured key moments", "Quick delivery"));
                bad.addAll(List.of("Blurry or shaky footage", "Missed key moments", "Poor angles", "Late delivery"));
            }
            case INSPECTION -> {
                good.addAll(List.of("Detailed inspection", "Found the issues", "Clear photos & report", "Covered every area"));
                bad.addAll(List.of("Report not clear", "Missed some areas", "Poor image quality", "Report delayed"));
            }
            case CLEANING -> {
                good.addAll(List.of("Spotless cleaning", "Covered every panel", "No damage", "Less water used"));
                bad.addAll(List.of("Spots left uncleaned", "Water wastage", "Damage concerns", "Took too long"));
            }
            case DELIVERY -> {
                good.addAll(List.of("Safe delivery", "On-time drop", "Careful handling"));
                bad.addAll(List.of("Package damaged", "Wrong drop point", "Delivery delayed"));
            }
            default -> {
                good.add("Job done well");
                bad.add("Job not done properly");
            }
        }
        good.addAll(List.of("On time", "Professional & polite", "Explained the process", "Safe operation"));
        bad.addAll(List.of("Arrived late", "Unprofessional behaviour", "Didn't explain the process", "Safety concerns"));
        return new Options(List.copyOf(good), List.copyOf(bad));
    }

    /** Pilot, customer ku podra review. */
    private static Options forCustomer(Kind kind) {
        List<String> good = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        switch (kind) {
            case SPRAYING -> {
                good.addAll(List.of("Field boundary marked", "Water ready for mixing", "Chemicals ready on time"));
                bad.addAll(List.of("No water for mixing", "Chemicals not ready", "Field different from booking"));
            }
            case SURVEY -> {
                good.addAll(List.of("Boundary points shared", "Access permission arranged"));
                bad.addAll(List.of("No access permission", "Area larger than booked"));
            }
            case PHOTOGRAPHY -> {
                good.addAll(List.of("Event schedule shared", "Clear shot list"));
                bad.addAll(List.of("Schedule changed last minute", "No-fly restrictions at venue"));
            }
            case INSPECTION -> {
                good.addAll(List.of("Site access arranged", "Clear inspection scope"));
                bad.addAll(List.of("Site access delayed", "Scope changed on site"));
            }
            case CLEANING -> {
                good.addAll(List.of("Water & power ready", "Panels easy to access"));
                bad.addAll(List.of("No water / power access", "Panels hard to access"));
            }
            case DELIVERY -> {
                good.addAll(List.of("Package ready on time", "Clear drop point"));
                bad.addAll(List.of("Package not ready", "Drop point unclear"));
            }
            default -> { }
        }
        good.addAll(List.of("Site ready on time", "Clear instructions", "Easy to find location", "Polite & cooperative", "Safe take-off area"));
        bad.addAll(List.of("Kept me waiting", "Hard to find location", "Unclear requirements", "Unsafe area / obstacles", "Rude behaviour"));
        return new Options(List.copyOf(good), List.copyOf(bad));
    }

    private static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }
}
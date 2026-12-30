package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.MobileUserExportRow;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.ReferralCodeEntity;
import com.vayurathaEcom.vayuecom.enitity.User;
import com.vayurathaEcom.vayuecom.enums.AuthProvider;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.repository.ReferralCodeRepository;
import com.vayurathaEcom.vayuecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Admin-side export and import of mobile app users (the customer accounts). */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobileUserAdminService {

    private static final String COMPANY = "Vayuratha Private Limited";
    private static final String EMAIL_PATTERN = "^[\\w.+-]+@[\\w.-]+\\.[a-zA-Z]{2,}$";
    private static final String MOBILE_PATTERN = "^[6-9]\\d{9}$";

    private final UserRepository userRepository;
    private final ReferralCodeRepository referralCodeRepository;
    private final FileExportImportService fileService;
    private final ReferralCodeService referralCodeService;
    private final PasswordEncoder passwordEncoder;

    /**
     * User id -> the referral code the customer sees in the app and friends can register with.
     * User.referralCode is a different, older code that sign-up does not accept, so it is not shown.
     * Users who never opened "Refer a Friend" have no code and are missing from the map.
     */
    @Transactional(readOnly = true)
    public Map<Long, String> appReferralCodes(List<User> users) {
        return referralCodeRepository.findByUserIdIn(users.stream().map(User::getId).toList()).stream()
                .collect(Collectors.toMap(ReferralCodeEntity::getUserId, ReferralCodeEntity::getCode));
    }

    @Transactional(readOnly = true)
    public ByteArrayInputStream exportUsers(ExportType exportType, List<Long> userIds) {
        if (exportType == null) {
            throw new RuntimeException("Export type is required (EXCEL, CSV, PDF)");
        }

        List<User> users = (userIds != null && !userIds.isEmpty())
                ? userRepository.findAllById(userIds)
                : userRepository.findAll();

        Map<Long, String> codes = appReferralCodes(users);
        List<MobileUserExportRow> rows = users.stream()
                .sorted(Comparator.comparing(User::getId))
                .map(u -> MobileUserExportRow.builder()
                        .id(u.getId())
                        .name(u.getName())
                        .email(u.getEmail())
                        .mobile(u.getMobile())
                        .referralCode(codes.get(u.getId()))
                        .referralCount(userRepository.countByReferredBy_Id(u.getId()))
                        .active(Boolean.TRUE.equals(u.getActive()) ? "Yes" : "No")
                        .createdAt(u.getCreatedAt())
                        .build())
                .toList();

        if (rows.isEmpty()) {
            throw new RuntimeException("No mobile users found to export");
        }

        log.info("Exporting {} mobile users as {}", rows.size(), exportType);
        return fileService.export(rows, exportType, COMPANY, "Mobile Users Report", MobileUserExportRow.class);
    }

    /**
     * Creates mobile app accounts from a file with columns Name, Email, Mobile.
     * Imported accounts get a random password: the user signs in after resetting it
     * (or through the mobile OTP flow). Existing email/mobile numbers are skipped.
     */
    @Transactional
    public ImportResult<User> importUsers(MultipartFile file) {
        GenericImporter.RowMapper<User> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public User mapExcelRow(Row row, int rowNum) {
                return parseRow(
                        GenericImporter.cellToString(row.getCell(0)),
                        GenericImporter.cellToString(row.getCell(1)),
                        GenericImporter.cellToString(row.getCell(2)));
            }

            @Override
            public User mapCsvRow(String[] cols, int rowNum) {
                return parseRow(col(cols, 0), col(cols, 1), col(cols, 2));
            }

            private String col(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<User> checker = (item, existing) -> {
            if (userRepository.existsByEmail(item.getEmail())) {
                return "Email already registered: " + item.getEmail();
            }
            if (userRepository.existsByMobile(item.getMobile())) {
                return "Mobile already registered: " + item.getMobile();
            }
            for (User u : existing) {
                if (u.getEmail().equalsIgnoreCase(item.getEmail())) {
                    return "Duplicate email in file: " + item.getEmail();
                }
                if (u.getMobile().equals(item.getMobile())) {
                    return "Duplicate mobile in file: " + item.getMobile();
                }
            }
            return null;
        };

        ImportResult<User> result = fileService.importFile(file, mapper, checker);

        Set<String> usedCodes = new HashSet<>();
        for (User user : result.getSuccessItems()) {
            String code;
            do {
                code = referralCodeService.generateReferralCode();
            } while (!usedCodes.add(code));
            user.setReferralCode(code);
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            userRepository.save(user);
        }
        log.info("Imported {} mobile users", result.getSuccessItems().size());
        return result;
    }

    private User parseRow(String name, String email, String mobile) {
        if (name == null || name.isBlank()) {
            throw new RuntimeException("Name is required");
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!cleanEmail.matches(EMAIL_PATTERN)) {
            throw new RuntimeException("Invalid email: " + email);
        }
        String cleanMobile = mobile == null ? "" : mobile.replaceAll("[\\s-]", "");
        if (cleanMobile.startsWith("+91")) cleanMobile = cleanMobile.substring(3);
        if (!cleanMobile.matches(MOBILE_PATTERN)) {
            throw new RuntimeException("Invalid mobile (10 digits): " + mobile);
        }

        return User.builder()
                .name(name.trim())
                .email(cleanEmail)
                .mobile(cleanMobile)
                .profileImage("")
                .authProvider(AuthProvider.LOCAL)
                .emailVerified(false)
                .mobileVerified(false)
                .active(true)
                .build();
    }
}

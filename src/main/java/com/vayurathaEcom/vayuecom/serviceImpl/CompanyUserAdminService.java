package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.response.CompanyUserExportRow;
import com.vayurathaEcom.vayuecom.component.FileExportImportService;
import com.vayurathaEcom.vayuecom.component.imports.GenericImporter;
import com.vayurathaEcom.vayuecom.component.imports.ImportResult;
import com.vayurathaEcom.vayuecom.enitity.CompanyUser;
import com.vayurathaEcom.vayuecom.enitity.Role;
import com.vayurathaEcom.vayuecom.enums.ExportType;
import com.vayurathaEcom.vayuecom.repository.CompanyUserRepository;
import com.vayurathaEcom.vayuecom.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Admin-side export and import of dashboard (company) users. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyUserAdminService {

    private static final String COMPANY = "Vayuratha Private Limited";
    private static final String EMAIL_PATTERN = "^[\\w.+-]+@[\\w.-]+\\.[a-zA-Z]{2,}$";
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final CompanyUserRepository companyUserRepository;
    private final RoleRepository roleRepository;
    private final FileExportImportService fileService;
    private final PasswordEncoder passwordEncoder;

    /**
     * userIds given: exactly those users (archived included, since they were picked by hand).
     * No ids: every user that is not archived.
     */
    @Transactional(readOnly = true)
    public ByteArrayInputStream exportUsers(ExportType exportType, List<Long> userIds) {
        if (exportType == null) {
            throw new RuntimeException("Export type is required (EXCEL, CSV, PDF)");
        }

        List<CompanyUser> users = (userIds != null && !userIds.isEmpty())
                ? companyUserRepository.findAllById(userIds)
                : companyUserRepository.findAll().stream()
                        .filter(u -> !Boolean.TRUE.equals(u.getArchived()))
                        .toList();

        List<CompanyUserExportRow> rows = users.stream()
                .sorted(Comparator.comparing(CompanyUser::getId))
                .map(u -> CompanyUserExportRow.builder()
                        .id(u.getId())
                        .name(u.getName())
                        .email(u.getEmail())
                        .role(u.getRole() != null ? u.getRole().getName() : "")
                        .active(yesNo(u.getActive()))
                        .twoFactorEnabled(yesNo(u.getTwoFactorEnabled()))
                        .archived(yesNo(u.getArchived()))
                        .createdAt(u.getCreatedAt())
                        .build())
                .toList();

        if (rows.isEmpty()) {
            throw new RuntimeException("No users found to export");
        }

        log.info("Exporting {} company users as {}", rows.size(), exportType);
        return fileService.export(rows, exportType, COMPANY, "Dashboard Users Report", CompanyUserExportRow.class);
    }

    /**
     * Creates dashboard users from a file with columns Name, Email, Role, Password.
     * Role is matched by name (case-insensitive) and must not be archived.
     * The password is stored hashed, the same way as the Add User form does it;
     * existing emails are reported as errors, not overwritten.
     */
    @Transactional
    public ImportResult<CompanyUser> importUsers(MultipartFile file) {
        List<Role> roles = roleRepository.findAll().stream()
                .filter(r -> !Boolean.TRUE.equals(r.getArchived()))
                .toList();

        GenericImporter.RowMapper<CompanyUser> mapper = new GenericImporter.RowMapper<>() {
            @Override
            public CompanyUser mapExcelRow(Row row, int rowNum) {
                return parseRow(
                        GenericImporter.cellToString(row.getCell(0)),
                        GenericImporter.cellToString(row.getCell(1)),
                        GenericImporter.cellToString(row.getCell(2)),
                        GenericImporter.cellToString(row.getCell(3)),
                        roles);
            }

            @Override
            public CompanyUser mapCsvRow(String[] cols, int rowNum) {
                return parseRow(col(cols, 0), col(cols, 1), col(cols, 2), col(cols, 3), roles);
            }

            private String col(String[] cols, int i) {
                return i < cols.length ? cols[i].trim() : "";
            }
        };

        GenericImporter.DuplicateChecker<CompanyUser> checker = (item, existing) -> {
            if (companyUserRepository.findByEmail(item.getEmail()).isPresent()) {
                return "Email already registered: " + item.getEmail();
            }
            for (CompanyUser u : existing) {
                if (u.getEmail().equalsIgnoreCase(item.getEmail())) {
                    return "Duplicate email in file: " + item.getEmail();
                }
            }
            return null;
        };

        ImportResult<CompanyUser> result = fileService.importFile(file, mapper, checker);
        companyUserRepository.saveAll(result.getSuccessItems());
        log.info("Imported {} company users", result.getSuccessItems().size());
        return result;
    }

    private CompanyUser parseRow(String name, String email, String roleName, String password, List<Role> roles) {
        if (name == null || name.isBlank()) {
            throw new RuntimeException("Name is required");
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!cleanEmail.matches(EMAIL_PATTERN)) {
            throw new RuntimeException("Invalid email: " + email);
        }
        if (roleName == null || roleName.isBlank()) {
            throw new RuntimeException("Role is required");
        }
        Role role = roles.stream()
                .filter(r -> r.getName().equalsIgnoreCase(roleName.trim()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Unknown or archived role: " + roleName));
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new RuntimeException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        return CompanyUser.builder()
                .name(name.trim())
                .email(cleanEmail)
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(true)
                .build();
    }

    private static String yesNo(Boolean value) {
        return Boolean.TRUE.equals(value) ? "Yes" : "No";
    }
}

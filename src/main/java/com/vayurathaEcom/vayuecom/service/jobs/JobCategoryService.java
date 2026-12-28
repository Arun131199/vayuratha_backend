package com.vayurathaEcom.vayuecom.service.jobs;

import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobCategoryRequest;
import com.vayurathaEcom.vayuecom.DTO.jobs.JobDtos.JobCategoryResponse;
import com.vayurathaEcom.vayuecom.enitity.jobs.JobCategory;
import com.vayurathaEcom.vayuecom.enums.jobs.JobStatus;
import com.vayurathaEcom.vayuecom.repository.jobs.JobCategoryRepository;
import com.vayurathaEcom.vayuecom.repository.jobs.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobCategoryService {

    private final JobCategoryRepository categoryRepository;
    private final JobPostingRepository jobPostingRepository;

    /** includeHidden = true for the dashboard, false for the customer app. */
    @Transactional(readOnly = true)
    public List<JobCategoryResponse> list(boolean includeHidden) {
        Map<Long, Long> openCounts = jobPostingRepository.findByStatusOrderByCreatedAtDesc(JobStatus.OPEN).stream()
                .filter(job -> !Boolean.TRUE.equals(job.getArchived()) && job.getCategory() != null && !JobService.isFinished(job))
                .collect(Collectors.groupingBy(job -> job.getCategory().getId(), Collectors.counting()));

        return categoryRepository.findAll().stream()
                .filter(c -> includeHidden || Boolean.TRUE.equals(c.getActive()))
                .sorted(Comparator.comparing(JobCategory::getDisplayOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(JobCategory::getId))
                .map(c -> toResponse(c, openCounts.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    @Transactional
    public JobCategoryResponse create(JobCategoryRequest req) {
        String name = req.name().trim();
        requireUniqueName(name, null);
        int nextOrder = categoryRepository.findAll().stream()
                .map(JobCategory::getDisplayOrder)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
        return toResponse(categoryRepository.save(JobCategory.builder()
                .name(name)
                .description(trimOrNull(req.description()))
                .icon(trimOrNull(req.icon()))
                .active(req.active() == null || req.active())
                .displayOrder(nextOrder)
                .build()), 0);
    }

    @Transactional
    public JobCategoryResponse update(Long id, JobCategoryRequest req) {
        JobCategory category = find(id);
        String name = req.name().trim();
        requireUniqueName(name, id);
        category.setName(name);
        category.setDescription(trimOrNull(req.description()));
        category.setIcon(trimOrNull(req.icon()));
        if (req.active() != null) category.setActive(req.active());
        categoryRepository.save(category);
        return list(true).stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    /** Closed and archived jobs count too: they still point at the category. */
    @Transactional
    public void delete(Long id) {
        JobCategory category = find(id);
        long linked = jobPostingRepository.countByCategory_Id(id);
        if (linked > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete \"" + category.getName() + "\": "
                    + linked + " job(s) use it (closed and archived jobs included). Move them first, or hide the category.");
        }
        categoryRepository.delete(category);
    }

    @Transactional
    public List<JobCategoryResponse> reorder(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category IDs are required");
        }
        if (new HashSet<>(categoryIds).size() != categoryIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate category IDs are not allowed");
        }
        List<JobCategory> categories = categoryRepository.findAllById(categoryIds);
        if (categories.size() != categoryIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more job categories not found");
        }
        categories.forEach(c -> c.setDisplayOrder(categoryIds.indexOf(c.getId()) + 1));
        categoryRepository.saveAll(categories);
        return list(true);
    }

    private JobCategory find(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job category not found"));
    }

    private void requireUniqueName(String name, Long ownId) {
        categoryRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Job category already exists: " + name);
                });
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static JobCategoryResponse toResponse(JobCategory c, long openJobs) {
        return new JobCategoryResponse(c.getId(), c.getName(), c.getDescription(), c.getIcon(),
                c.getDisplayOrder(), c.getActive(), openJobs);
    }
}

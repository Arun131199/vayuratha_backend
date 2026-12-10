package com.vayurathaEcom.vayuecom.repository.tasks;

import com.vayurathaEcom.vayuecom.enitity.TaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TasksRepository extends JpaRepository<TaskEntity,Long> {
    List<TaskEntity> findAllByOrderByCreatedAtDesc();
    List<TaskEntity> findByAssignedToUserIdOrderByDueDateAscIdDesc(Long userId);
}

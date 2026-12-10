package com.vayurathaEcom.vayuecom.repository.tasks;

import com.vayurathaEcom.vayuecom.enitity.TaskRemark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TaskRemarkRepository extends JpaRepository<TaskRemark,Long> {
    List<TaskRemark> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
    List<TaskRemark> findByTaskIdInOrderByCreatedAtAscIdAsc(List<Long> taskIds);
}

package com.vayurathaEcom.vayuecom.repository;

import com.vayurathaEcom.vayuecom.enitity.RpcRemark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RpcRemarkRepository extends JpaRepository<RpcRemark, Long> {
    List<RpcRemark> findByRpcEnroll_IdOrderByCreatedAtDesc(Long rpcEnrollId);
}
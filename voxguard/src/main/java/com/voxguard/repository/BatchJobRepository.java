package com.voxguard.repository;

import com.voxguard.entity.BatchJob;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchJobRepository extends JpaRepository<BatchJob, String> {
}

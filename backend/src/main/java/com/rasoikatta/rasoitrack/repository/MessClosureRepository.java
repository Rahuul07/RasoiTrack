package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MessClosure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MessClosureRepository extends JpaRepository<MessClosure, Long> {
    List<MessClosure> findAllByOrderByStartDateDesc();
    List<MessClosure> findAllByClosureStatusOrderByStartDateAsc(MessClosure.ClosureStatus status);
}

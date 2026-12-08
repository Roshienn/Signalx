package com.signalx.incidentservice.repository;

import com.signalx.incidentservice.model.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
}

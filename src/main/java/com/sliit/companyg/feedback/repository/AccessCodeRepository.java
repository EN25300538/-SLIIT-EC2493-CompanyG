package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.AccessCode;

import java.util.List;
import java.util.Optional;

public interface AccessCodeRepository {


    AccessCode save(AccessCode accessCode);

  
    List<AccessCode> saveAll(List<AccessCode> accessCodes);

    
    Optional<AccessCode> findByCode(String code);

 
    List<AccessCode> findBySessionId(Long sessionId);

    boolean markUsedIfUnused(Long sessionId, String code);

  
    int countUnusedBySessionId(Long sessionId);
}

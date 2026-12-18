package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.FeedbackSession;
import com.sliit.companyg.feedback.domain.SessionStatus;

import java.util.List;
import java.util.Optional;


public interface SessionRepository {


    Optional<FeedbackSession> findById(Long id);

 
    Optional<FeedbackSession> findByQrToken(String qrToken);

 
    List<FeedbackSession> findAll();

  
    List<FeedbackSession> findByStatus(SessionStatus status);

  
    FeedbackSession save(FeedbackSession session);


    void updateStatus(Long sessionId, SessionStatus status);

   
    void deleteById(int sessionId);
}

package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.Question;

import java.util.List;
import java.util.Optional;


public interface QuestionRepository {


    Optional<Question> findById(Long id);


    List<Question> findAll();

  
    List<Question> findActive();


    List<Question> findBySessionId(Long sessionId);


    Question save(Question question);


    void deactivate(Long id);

    void assignToSession(Long sessionId, Long questionId, int displayOrder);
}

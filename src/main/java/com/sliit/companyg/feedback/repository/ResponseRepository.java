package com.sliit.companyg.feedback.repository;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.Response;

import java.util.List;


public interface ResponseRepository {


    Response save(Response response);

 
    List<Response> findBySessionId(Long sessionId);


    int countBySessionId(Long sessionId);


    List<Answer> findAnswersBySessionId(Long sessionId);
}

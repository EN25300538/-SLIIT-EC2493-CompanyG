package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;

import java.util.List;

/**
 * Strategy interface for computing feedback statistics.
 */
public interface AnalysisStrategy {
    QuestionAnalysis analyze(Question question, List<Answer> answers);
}

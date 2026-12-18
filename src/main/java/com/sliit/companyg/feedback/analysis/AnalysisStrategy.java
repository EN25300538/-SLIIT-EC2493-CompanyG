package com.sliit.companyg.feedback.analysis;

import com.sliit.companyg.feedback.domain.Answer;
import com.sliit.companyg.feedback.domain.Question;
import com.sliit.companyg.feedback.domain.QuestionAnalysis;

import java.util.List;

/**
 * Strategy interface for computing question-level feedback statistics.
 */
public interface AnalysisStrategy {

    /**
     * Computes analysis results for {@code question} over the supplied {@code answers}.
     *
     * @param question target feedback question
     * @param answers  session answers (may include answers for other questions)
     * @return immutable {@link QuestionAnalysis} summary
     */
    QuestionAnalysis analyze(Question question, List<Answer> answers);
}

package com.corplearning.common;

import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;

@Service
public class TrainerCohortService {

    private final TrainerCohortAssignmentRepository cohortRepository;

    public TrainerCohortService(TrainerCohortAssignmentRepository cohortRepository) {
        this.cohortRepository = cohortRepository;
    }

    public String resolveDepartment(HttpServletRequest request) {
        String username = RequestContext.oauthSubject(request);
        if (username != null) {
            return cohortRepository.findById(username)
                    .map(TrainerCohortAssignment::getDepartment)
                    .orElse("Operations");
        }
        return "Operations";
    }
}

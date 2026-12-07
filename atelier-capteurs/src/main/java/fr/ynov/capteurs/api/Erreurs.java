package fr.ynov.capteurs.api;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class Erreurs {
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail conflitConcurrent() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_FAILED, "La version du capteur a changé");
    }
}

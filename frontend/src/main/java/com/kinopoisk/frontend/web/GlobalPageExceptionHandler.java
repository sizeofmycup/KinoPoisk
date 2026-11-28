package com.kinopoisk.frontend.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ControllerAdvice
public class GlobalPageExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalPageExceptionHandler.class);

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(Exception ex, Model model) {
        log.warn("Страница не найдена: {}", ex.getMessage());
        model.addAttribute("message", "Страница не найдена.");
        return "not-found";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String handleAny(Exception ex, HttpServletRequest request, Model model) {
        log.error("Ошибка при отображении {}", request.getRequestURI(), ex);
        model.addAttribute("message", "Произошла ошибка: " + ex.getMessage());
        return "not-found";
    }
}

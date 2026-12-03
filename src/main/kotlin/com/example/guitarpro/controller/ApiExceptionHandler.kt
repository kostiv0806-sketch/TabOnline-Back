package com.example.guitarpro.controller

import com.example.guitarpro.service.ServiceException
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ServiceException::class)
    fun handle(error: ServiceException, response: HttpServletResponse) {
        val status = when (error) {
            is ServiceException.InvalidRegistration, is ServiceException.InvalidUpload -> HttpStatus.BAD_REQUEST
            is ServiceException.LoginTaken -> HttpStatus.CONFLICT
            is ServiceException.AccountRequired -> HttpStatus.UNAUTHORIZED
            is ServiceException.TabNotFound -> HttpStatus.NOT_FOUND
        }
        response.sendError(status.value(), error.message)
    }
}

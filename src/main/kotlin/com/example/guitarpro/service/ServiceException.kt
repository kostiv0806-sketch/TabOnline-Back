package com.example.guitarpro.service

sealed class ServiceException(message: String) : RuntimeException(message) {
    class InvalidRegistration : ServiceException("Invalid login or password")
    class LoginTaken : ServiceException("Login is already taken")
    class InvalidUpload(message: String) : ServiceException(message)
    class AccountRequired : ServiceException("Sign in again")
    class TabNotFound : ServiceException("Tab not found")
}

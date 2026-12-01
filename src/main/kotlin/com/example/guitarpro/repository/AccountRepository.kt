package com.example.guitarpro.repository

import com.example.guitarpro.entity.Account
import org.springframework.data.jpa.repository.JpaRepository

interface AccountRepository : JpaRepository<Account, Long> {
    fun findByLogin(login: String): Account?
}

package com.example.guitarpro.repository

import com.example.guitarpro.dto.TabSummary
import com.example.guitarpro.entity.GuitarTab
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface GuitarTabRepository : JpaRepository<GuitarTab, Long> {

    @Query("""
        select new com.example.guitarpro.dto.TabSummary(
            tab.id, tab.filename, coalesce(tab.title, tab.filename), tab.artist, tab.uploadedAt
        )
        from GuitarTab tab where tab.id = :id and tab.owner.login = :login
    """)
    fun findSummaryForOwner(@Param("id") id: Long, @Param("login") login: String): TabSummary?

    @Query(
        value = """
            select new com.example.guitarpro.dto.TabSummary(
                tab.id, tab.filename, coalesce(tab.title, tab.filename), tab.artist, tab.uploadedAt
            )
            from GuitarTab tab
            where tab.owner.login = :login
            order by tab.uploadedAt desc nulls last, tab.id desc
        """,
        countQuery = """
            select count(tab) from GuitarTab tab where tab.owner.login = :login
        """
    )
    fun findAllForOwner(@Param("login") login: String, pageable: Pageable): Page<TabSummary>

    fun findByIdAndOwner_Login(id: Long, login: String): GuitarTab?
}

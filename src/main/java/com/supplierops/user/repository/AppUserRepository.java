package com.supplierops.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;

import jakarta.persistence.LockModeType;

/**
 * Accesso agli utenti. La ricerca per email è {@code IgnoreCase} perché il database garantisce
 * l'unicità su {@code lower(email)}: l'applicazione non deve fidarsi del caso digitato dal client.
 */
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /**
     * Elenco paginato con filtro facoltativo su email e nome, senza distinzione di maiuscole.
     *
     * <p>Il termine arriva già pronto da {@code SearchTerm}, che lo porta in minuscolo e rende
     * letterali i caratteri jolly: {@code escape '!'} è la controparte di quell'escaping. Un
     * parametro {@code null} non restringe il risultato, come nelle liste di fornitori, prodotti e
     * ordini.</p>
     */
    @Query("""
            select u from AppUser u
             where (:q is null or lower(u.email) like :q escape '!'
                    or lower(u.fullName) like :q escape '!')
            """)
    Page<AppUser> search(@Param("q") String q, Pageable pageable);

    /**
     * Blocca le righe di tutti gli amministratori attivi, in ordine di id, fino alla fine della
     * transazione ({@code select … for update}).
     *
     * <p>Serve alle regole che impediscono di restare senza amministratori attivi: il conteggio
     * degli amministratori è un dato letto per decidere una scrittura, e due disattivazioni
     * simultanee degli ultimi due amministratori leggerebbero entrambe «due» e procederebbero
     * insieme. Con il lock la seconda transazione attende il commit della prima e legge lo stato
     * aggiornato. L'ordine di id rende l'attesa priva di deadlock: tutte le transazioni prendono le
     * stesse righe nello stesso ordine.</p>
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from AppUser u
             where u.active = true
               and :role member of u.roles
             order by u.id
            """)
    List<AppUser> lockActiveAdmins(@Param("role") UserRole role);
}

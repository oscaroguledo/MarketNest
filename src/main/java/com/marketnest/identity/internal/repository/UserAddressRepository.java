package com.marketnest.identity.internal.repository;

import com.marketnest.identity.internal.entity.UserAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

// add, remove and change the default through User, not here
public interface UserAddressRepository extends JpaRepository<UserAddress, UUID> {

    List<UserAddress> findAllByUserIdOrderByCreatedAtAsc(UUID userId);

    // scoped to the user so nobody can load someone else's address
    Optional<UserAddress> findByIdAndUserId(UUID id, UUID userId);

    @Query("select a from UserAddress a where a.user.id = :userId and a.isDefault = true")
    Optional<UserAddress> findDefaultByUserId(@Param("userId") UUID userId);
}

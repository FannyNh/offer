package com.thirdmoira.offer_backend.data;

import com.thirdmoira.offer_backend.data.entities.UserEntity;
import com.thirdmoira.offer_backend.data.entities.UserDefaultTaxEntity;
import com.thirdmoira.offer_backend.data.exceptions.EmailAlreadyExistException;
import com.thirdmoira.offer_backend.data.exceptions.UserNotExistException;
import com.thirdmoira.offer_backend.data.jpa.UserJpaRepository;
import com.thirdmoira.offer_backend.data.jpa.UserDefaultTaxJpaRepository;
import com.thirdmoira.offer_backend.data.mappers.EntityDomainUserMapper;
import com.thirdmoira.offer_backend.domain.models.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class UserRepository {
    @Autowired
    private  UserJpaRepository jpaRepository;
    @Autowired
    private EntityDomainUserMapper entityDomainUserMapper;
    @Autowired
    private UserDefaultTaxJpaRepository defaultTaxJpaRepository;
    @Transactional
    public User createOrUpdate(String firstName, String lastName, String email, Long groupId, Long userId, String idpId) {

        UserEntity user = entityDomainUserMapper.toEntity(firstName, lastName, email, groupId,userId,idpId);
        if(user.getUserId() == null) {
            checkEmailExist(user);
        }else{
            checkUserExist(user);
        }
        UserEntity save = jpaRepository.save(user);
        return entityDomainUserMapper.toDomain(save);
    }

    private void checkUserExist(UserEntity user) {
        if (!jpaRepository.existsById(user.getUserId())) {
            throw new UserNotExistException("User with id: " + user.getUserId() + " does not exist");
        }
    }

    private UserDefaultTaxEntity findDefaultTax(Long userId) {
        if (userId == null) {
            throw new UserNotExistException("User does not exist");
        }
        return defaultTaxJpaRepository.findById(userId)
                .orElseThrow(() -> new UserNotExistException("User with id: " + userId + " does not exist"));
    }

    @Transactional(readOnly = true)
    public Long getDefaultTaxId(Long userId) {
        return findDefaultTax(userId).getDefaultTaxId();
    }

    @Transactional
    public void setDefaultTaxId(Long userId, Long taxId) {
        UserDefaultTaxEntity user = findDefaultTax(userId);
        user.setDefaultTaxId(taxId);
        defaultTaxJpaRepository.save(user);
    }

    private void checkEmailExist(UserEntity user) {
        Optional<UserEntity> byEmail = jpaRepository.findByEmail(user.getEmail());
        byEmail.ifPresent(it -> {
            throw new EmailAlreadyExistException("user with email :" + it.getEmail() + "already exist");
        });
    }

    public List<User> get() {
        List<UserEntity> users = jpaRepository.findAll();
        return users.stream()
                .map(entityDomainUserMapper::toDomain)
                .toList();
    }


    public void delete(long id) {
     jpaRepository.deleteById(id);
    }

    public User getUserByUid(String uid) {
        return jpaRepository.findOneByIdpId(uid)
                .map(entityDomainUserMapper::toDomain)
                .orElseThrow(() -> new UserNotExistException("User with uid: " + uid + " does not exist"));
    }

}

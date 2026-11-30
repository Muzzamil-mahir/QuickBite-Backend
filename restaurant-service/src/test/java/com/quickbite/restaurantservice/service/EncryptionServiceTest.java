package com.quickbite.restaurantservice.service;

import org.junit.jupiter.api.Test;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

import java.security.NoSuchAlgorithmException;
import static org.assertj.core.api.Assertions.*;

public class EncryptionServiceTest {

    private EncryptionService encryptionService = new EncryptionService(generateKey());
    public static SecretKey generateKey(){
        KeyGenerator keyGenerator;
        try{
            keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(256);
        }catch (NoSuchAlgorithmException e){
            throw new RuntimeException(e);
        }
        return keyGenerator.generateKey();
    }

    @Test
    public void shouldThrowExceptionWhenPlaintextIsNull(){
        assertThatThrownBy(() -> encryptionService.encrypt(null)).isInstanceOf(IllegalArgumentException.class);
    }
}

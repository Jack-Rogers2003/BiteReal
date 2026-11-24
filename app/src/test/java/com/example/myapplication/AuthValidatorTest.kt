package com.example.myapplication

import com.example.myapplication.ui.screens.auth.AuthValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {
    @Test
    fun validSignInPasses() {
        assertNull(AuthValidator.validateSignIn("chef@bitereal.app", "secret123"))
    }

    @Test
    fun invalidEmailFails() {
        assertNotNull(AuthValidator.validateEmail(""))
        assertNotNull(AuthValidator.validateEmail("not-an-email"))
        assertNotNull(AuthValidator.validateSignIn("bad@", "secret123"))
    }

    @Test
    fun blankPasswordFailsSignIn() {
        assertNotNull(AuthValidator.validateSignIn("chef@bitereal.app", "   "))
    }

    @Test
    fun validSignUpPasses() {
        assertNull(AuthValidator.validateSignUp("chef@bitereal.app", "secret123", "@pasta_chef"))
    }

    @Test
    fun invalidUsernameOrShortPasswordFailsSignUp() {
        assertNotNull(AuthValidator.validateSignUp("chef@bitereal.app", "secret123", "ab"))
        assertNotNull(AuthValidator.validateSignUp("chef@bitereal.app", "secret123", "bad user!"))
        assertNotNull(AuthValidator.validateSignUp("chef@bitereal.app", "12345", "pasta_chef"))
    }
}

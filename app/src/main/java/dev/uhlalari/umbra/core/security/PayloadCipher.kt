package dev.uhlalari.umbra.core.security

interface PayloadCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(sealed: ByteArray): ByteArray
}

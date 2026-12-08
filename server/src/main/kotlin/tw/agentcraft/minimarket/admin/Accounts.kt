package tw.agentcraft.minimarket.admin

import org.springframework.stereotype.Service
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.core.userdetails.*
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.dao.DuplicateKeyException

@Service
class Accounts(private val jdbc: JdbcTemplate, private val encoder: PasswordEncoder) : UserDetailsService {
    override fun loadUserByUsername(username: String): UserDetails = jdbc.query(
        "SELECT username,password_hash,role FROM store_accounts WHERE username=?",
        { rs, _ -> User.withUsername(rs.getString(1)).password(rs.getString(2)).roles(rs.getString(3)).build() }, username
    ).firstOrNull() ?: throw UsernameNotFoundException("登入失敗")

    fun seedDemo(password: CharArray) {
        save("manager@test.com", "MANAGER", password, password.copyOf(), true)
    }

    fun create(username: String, role: String, password: CharArray, confirmation: CharArray) {
        save(username, role, password, confirmation, false)
    }

    private fun save(username: String, role: String, password: CharArray, confirmation: CharArray, replace: Boolean) {
        try {
            require(username.matches(Regex("[A-Za-z0-9@._+-]{1,160}"))) { "帳號限 1 至 160 個英數字或 @._+-" }
            require(role in setOf("MANAGER", "STAFF")) { "角色須為 MANAGER 或 STAFF" }
            require(password.size >= 12 && String(password).toByteArray(Charsets.UTF_8).size <= 72) { "密碼至少 12 字元且 UTF-8 不超過 72 位元組" }
            require(password.contentEquals(confirmation)) { "兩次密碼不一致" }
            val sql = "INSERT INTO store_accounts(username,password_hash,role) VALUES (?,?,?)" +
                if (replace) " ON CONFLICT (username) DO UPDATE SET password_hash=EXCLUDED.password_hash,role=EXCLUDED.role" else ""
            try { jdbc.update(sql, username, encoder.encode(String(password)), role) }
            catch (_: DuplicateKeyException) { throw IllegalArgumentException("帳號已存在") }
        } finally { password.fill('\u0000'); confirmation.fill('\u0000') }
    }
}

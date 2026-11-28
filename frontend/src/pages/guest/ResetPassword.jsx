
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { motion } from 'motion/react'
import { Eye, EyeOff, LockKeyhole, CheckCircle2 } from 'lucide-react'
import '../../styles/ResetPassword.css'

function ResetPassword() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')

  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState(false)

  const handleSubmit = (e) => {
    e.preventDefault()
    setError('')

    if (!token) {
      setError('Invalid or missing password reset link.')
      return
    }

    if (password.length < 8) {
      setError('Password must contain at least 8 characters.')
      return
    }

    if (password !== confirmPassword) {
      setError('Passwords do not match.')
      return
    }

    // Frontend preview only.
    // Backend API will securely update the password later.
    setSuccess(true)
  }

  return (
    <section className="reset-page">
      <motion.div
        className="reset-card"
        initial={{ opacity: 0, y: 30 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.6 }}
      >
        {!success ? (
          <>
            <div className="reset-icon">
              <LockKeyhole size={30} />
            </div>

            <span className="reset-eyebrow">RASOI KATTA</span>

            <h1>Create New Password</h1>

            <p className="reset-description">
              Choose a strong password to secure your
              Rasoi Katta account.
            </p>

            <form onSubmit={handleSubmit}>
              <label htmlFor="new-password">New Password</label>

              <div className="reset-input-wrapper">
                <input
                  id="new-password"
                  type={showPassword ? 'text' : 'password'}
                  placeholder="Enter new password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  minLength={8}
                />

                <button
                  type="button"
                  className="reset-eye-button"
                  onClick={() => setShowPassword(!showPassword)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? <EyeOff size={19} /> : <Eye size={19} />}
                </button>
              </div>

              <label htmlFor="confirm-password">
                Confirm New Password
              </label>

              <div className="reset-input-wrapper">
                <input
                  id="confirm-password"
                  type={showConfirmPassword ? 'text' : 'password'}
                  placeholder="Confirm new password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                  minLength={8}
                />

                <button
                  type="button"
                  className="reset-eye-button"
                  onClick={() =>
                    setShowConfirmPassword(!showConfirmPassword)
                  }
                  aria-label={
                    showConfirmPassword ? 'Hide password' : 'Show password'
                  }
                >
                  {showConfirmPassword ? (
                    <EyeOff size={19} />
                  ) : (
                    <Eye size={19} />
                  )}
                </button>
              </div>

              <p className="reset-hint">
                Use at least 8 characters for your password.
              </p>

              {error && <p className="reset-error">{error}</p>}

              <motion.button
                type="submit"
                className="reset-submit"
                whileHover={{ scale: 1.02 }}
                whileTap={{ scale: 0.98 }}
              >
                Reset Password
                <span>→</span>
              </motion.button>
            </form>

            <Link to="/login" className="reset-back-link">
              ← Back to Login
            </Link>
          </>
        ) : (
          <motion.div
            className="reset-success"
            initial={{ opacity: 0, scale: 0.9 }}
            animate={{ opacity: 1, scale: 1 }}
          >
            <CheckCircle2 size={55} />

            <span className="reset-eyebrow">RASOI KATTA</span>

            <h1>Password Reset Successful!</h1>

            <p>
              Your password reset form has been completed in preview mode.
              Once backend integration is added, your new password will
              actually be saved securely.
            </p>

            <Link to="/login" className="reset-submit reset-login-button">
              Go to Login →
            </Link>
          </motion.div>
        )}

        <div className="reset-footer">
          <span>♨</span>
          <p>Ghar Se Door, Ghar Jaisa</p>
        </div>
      </motion.div>
    </section>
  )
}

export default ResetPassword

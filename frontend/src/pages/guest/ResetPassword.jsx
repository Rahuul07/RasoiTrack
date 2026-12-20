import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { motion } from 'motion/react'
import {
  Eye,
  EyeOff,
  LockKeyhole,
  CheckCircle2,
} from 'lucide-react'

import { resetPassword } from '../../services/passwordResetService'
import '../../styles/ResetPassword.css'

function ResetPassword() {
  const [searchParams] = useSearchParams()
  const token = searchParams.get('token')

  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [success, setSuccess] = useState(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')

    if (!token) {
      setError('Invalid or missing password reset link.')
      return
    }

    const passwordRule =
      /^[A-Z](?=.*\d)(?=.*[^A-Za-z0-9\s]).{7,}$/

    if (password.length < 8 || password.length > 72) {
      setError('Password must contain 8 to 72 characters.')
      return
    }

    if (!passwordRule.test(password)) {
      setError(
        'Password must start with an uppercase letter and contain at least one number and one special character.'
      )
      return
    }

    if (password !== confirmPassword) {
      setError('Passwords do not match.')
      return
    }

    try {
      setLoading(true)
      await resetPassword(token, password)
      setSuccess(true)
    } catch (err) {
      setError(err.message || 'Unable to reset password.')
    } finally {
      setLoading(false)
    }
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

            {!token && (
              <p className="reset-error">
                This reset link is missing its token.
                Please request a new password reset link.
              </p>
            )}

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
                  maxLength={72}
                  disabled={!token || loading}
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
                  maxLength={72}
                  disabled={!token || loading}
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
                Start with an uppercase letter and include at least
                one number and one special character.
              </p>

              {error && <p className="reset-error">{error}</p>}

              <motion.button
                type="submit"
                className="reset-submit"
                whileHover={{ scale: 1.02 }}
                whileTap={{ scale: 0.98 }}
                disabled={!token || loading}
              >
                {loading ? 'Updating...' : 'Reset Password'}
                <span>→</span>
              </motion.button>
            </form>

            <Link to="/forgot-password" className="reset-back-link">
              Request a new reset link
            </Link>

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
              Your new password has been saved securely.
              You can now log in using your new password.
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
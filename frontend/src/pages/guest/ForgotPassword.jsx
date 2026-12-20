import { useState } from 'react'
import { Link } from 'react-router-dom'
import { motion } from 'motion/react'
import { requestPasswordReset } from '../../services/passwordResetService'
import '../../styles/ForgotPassword.css'

function ForgotPassword() {
  const [email, setEmail] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')

    if (!email.trim()) {
      setError('Please enter your registered email address.')
      return
    }

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      setError('Please enter a valid email address.')
      return
    }

    try {
      setLoading(true)
      await requestPasswordReset(email.trim())
      setSubmitted(true)
    } catch (err) {
      setError(err.message || 'Unable to submit your request.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="forgot-page">
      <motion.div
        className="forgot-card"
        initial={{ opacity: 0, y: 30 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.6 }}
      >
        <motion.div
          className="forgot-icon"
          initial={{ scale: 0.7, opacity: 0 }}
          animate={{ scale: 1, opacity: 1 }}
          transition={{ delay: 0.2, duration: 0.5 }}
        >
          <svg
            viewBox="0 0 24 24"
            width="35"
            height="35"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect x="3" y="5" width="18" height="14" rx="3" />
            <path d="m3 7 9 6 9-6" />
            <path d="M16 3.5a4 4 0 0 1 4 4" />
          </svg>
        </motion.div>

        {!submitted ? (
          <>
            <span className="forgot-eyebrow">ACCOUNT RECOVERY</span>

            <h1>Forgot Password?</h1>

            <p className="forgot-description">
              Don't worry, it happens! Enter your registered
              email address and we'll help you get back
              to your Rasoi Katta account.
            </p>

            <form onSubmit={handleSubmit} className="forgot-form">
              <label htmlFor="forgot-email">Email Address</label>

              <div className="forgot-input-wrapper">
                <svg
                  viewBox="0 0 24 24"
                  width="19"
                  height="19"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.7"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <rect x="3" y="5" width="18" height="14" rx="3" />
                  <path d="m3 7 9 6 9-6" />
                </svg>

                <input
                  id="forgot-email"
                  type="email"
                  placeholder="Enter your registered email"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value)
                    setError('')
                  }}
                  autoComplete="email"
                  required
                  disabled={loading}
                />
              </div>

              {error && <p className="forgot-error">{error}</p>}

              <button
                type="submit"
                className="forgot-submit"
                disabled={loading}
              >
                {loading ? 'Sending...' : 'Send Reset Link'}
                <span>→</span>
              </button>
            </form>

            <div className="forgot-back">
              <Link to="/login">
                <span>←</span> Back to Login
              </Link>
            </div>
          </>
        ) : (
          <motion.div
            className="forgot-success"
            initial={{ opacity: 0, y: 15 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <span className="forgot-eyebrow">REQUEST RECEIVED</span>

            <h1>Check Your Email</h1>

            <p>
              If an active account exists for this email address,
              password reset instructions have been sent.
            </p>

            <p className="forgot-email-display">{email}</p>

            <p className="forgot-note">
              The reset link is valid for 15 minutes.
              Please also check your spam folder.
            </p>

            <div className="forgot-back">
              <Link to="/login">
                <span>←</span> Back to Login
              </Link>
            </div>
          </motion.div>
        )}

        <div className="forgot-footer">
          <span>♨</span>
          RASOI KATTA
          <small>THE TASTE OF HOME</small>
        </div>
      </motion.div>
    </div>
  )
}

export default ForgotPassword
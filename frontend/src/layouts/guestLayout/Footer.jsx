
import { Link } from 'react-router-dom'
import { motion } from 'motion/react'
import { Mail } from 'lucide-react'
import '../../styles/Footer.css'

const scrollToTop = () => {
  window.scrollTo({
    top: 0,
    behavior: 'smooth',
  })
}

function Footer() {
  return (
    <footer className="site-footer">
      <div className="footer-main">

        {/* BRAND */}
        <motion.div
          className="footer-brand-section"
          initial={{ opacity: 0, y: 20 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          transition={{ duration: 0.6 }}
        >
          <Link to="/" className="footer-brand" onClick={scrollToTop}>
            <span className="footer-brand-icon">♨</span>
            <span>
              <strong>RASOI KATTA</strong>
              <small>THE TASTE OF HOME</small>
            </span>
          </Link>

          <p className="footer-description">
            A little warmth, a little comfort, and a feeling
            of home. Welcome to the world of Rasoi Katta.
          </p>

          <span className="footer-tagline">
            Ghar Se Door, Ghar Jaisa <span>♥</span>
          </span>
        </motion.div>

        {/* QUICK LINKS */}
        <div className="footer-column">
          <h3>Explore</h3>

          <Link to="/" onClick={scrollToTop}>
            Home <span>↗</span>
          </Link>

          <Link to="/about" onClick={scrollToTop}>
            Our Story <span>↗</span>
          </Link>

          <Link to="/contact" onClick={scrollToTop}>
            Contact Us <span>↗</span>
          </Link>
        </div>

        {/* ACCOUNT */}
        <div className="footer-column">
          <h3>Your Account</h3>

          <Link to="/login" onClick={scrollToTop}>
            Login <span>↗</span>
          </Link>

          <Link to="/register" onClick={scrollToTop}>
            Join Rasoi Katta <span>↗</span>
          </Link>
        </div>

        {/* CONTACT */}
        <div className="footer-column footer-contact">
          <h3>Get in Touch</h3>

          <div className="footer-contact-item">
            <span className="footer-contact-icon">☎</span>
            <div>
              <small>Call Us</small>
              <a href="tel:7338082153">7338082153</a>
            </div>
          </div>

          <div className="footer-contact-item">
            <span className="footer-contact-icon">⌖</span>
            <div>
              <small>Visit Us</small>
              <p>
                Near Krishna Medical College,<br />
                Sankeshwar
              </p>
            </div>
          </div>

          {/* SOCIAL LINKS */}
          <div className="footer-socials">

            <a
              href="https://www.instagram.com/rasoikattaofficial?knvt=MWZhZGF6cXBrNG0ybw%3D%3D&utm_source=qr"
              target="_blank"
              rel="noopener noreferrer"
              aria-label="Visit Rasoi Katta on Instagram"
              className="footer-social-link"
            >
              <svg
                viewBox="0 0 24 24"
                width="22"
                height="22"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.8"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <rect x="3" y="3" width="18" height="18" rx="5" />
                <circle cx="12" cy="12" r="4" />
                <circle cx="17.5" cy="6.5" r="0.8" fill="currentColor" />
              </svg>
              <span>Instagram</span>
            </a>

           <a
  href="https://mail.google.com/mail/?view=cm&fs=1&to=rasoikatta@gmail.com"
  target="_blank"
  rel="noopener noreferrer"
  aria-label="Email Rasoi Katta through Gmail"
  className="footer-social-link"
>
  <Mail size={22} strokeWidth={1.8} />
  <span>Gmail</span>
</a>
             

          </div>
        </div>

      </div>

      {/* CONTINUOUS DIVIDER - NO STAR */}
      <div className="footer-divider"></div>

      {/* BOTTOM BAR */}
      <div className="footer-bottom">
        <p>
          © {new Date().getFullYear()} Rasoi Katta.
          All rights reserved.
        </p>

        <p className="footer-made-with">
          Made with <span>♥</span> and warmth.
        </p>

        <button
          type="button"
          className="footer-back-top"
          onClick={scrollToTop}
        >
          Back to top ↑
        </button>
      </div>
    </footer>
  )
}

export default Footer

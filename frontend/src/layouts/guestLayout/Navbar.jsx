
import { useState } from 'react'
import { Link, NavLink } from 'react-router-dom'
import { AnimatePresence, motion } from 'motion/react'
import '../../styles/Navbar.css'

function BrandMark() {
  return (
    <svg viewBox="0 0 52 52" className="brand-mark" aria-hidden="true">
      <circle cx="26" cy="26" r="24" fill="none" stroke="currentColor" strokeWidth="1.2" />
      <path
        d="M15 25h22l-2 12H17l-2-12Z"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinejoin="round"
      />
      <path d="M12 24h28M19 20c-3-4 2-5 0-9M26 20c-3-4 2-5 0-9M33 20c-3-4 2-5 0-9"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
      />
      <path d="M20 41h12" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  )
}

function Navbar() {
  const [menuOpen, setMenuOpen] = useState(false)

  const closeMenu = () => setMenuOpen(false)

  const navLinkClass = ({ isActive }) =>
    `nav-link${isActive ? ' active' : ''}`

  return (
    <motion.header
      className="navbar"
      initial={{ opacity: 0, y: -24 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.7, ease: 'easeOut' }}
    >
      <div className="navbar-container">
        <nav className="navbar-side navbar-left" aria-label="Main navigation">
          <NavLink to="/" end className={navLinkClass} onClick={closeMenu}>
            Home
          </NavLink>
          <NavLink to="/about" className={navLinkClass} onClick={closeMenu}>
            Our Story
          </NavLink>
        </nav>

        <Link to="/" className="navbar-brand" onClick={closeMenu}>
          <BrandMark />
          <span className="brand-copy">
            <strong>RASOI KATTA</strong>
            <small>THE TASTE OF HOME</small>
          </span>
        </Link>

        <nav className="navbar-side navbar-right" aria-label="Account navigation">
          <NavLink to="/contact" className={navLinkClass} onClick={closeMenu}>
            Contact
          </NavLink>
          <Link to="/login" className="navbar-login" onClick={closeMenu}>
            Login <span>↗</span>
          </Link>
        </nav>

        <button
          type="button"
          className={`navbar-toggle ${menuOpen ? 'open' : ''}`}
          onClick={() => setMenuOpen((open) => !open)}
          aria-label={menuOpen ? 'Close navigation' : 'Open navigation'}
          aria-expanded={menuOpen}
        >
          <span />
          <span />
          <span />
        </button>
      </div>

      <AnimatePresence>
        {menuOpen && (
          <motion.nav
            className="mobile-menu"
            aria-label="Mobile navigation"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
            transition={{ duration: 0.3 }}
          >
            {[
              { label: 'Home', path: '/' },
              { label: 'Our Story', path: '/about' },
              { label: 'Contact', path: '/contact' },
            ].map((item, index) => (
              <motion.div
                key={item.path}
                initial={{ opacity: 0, x: -12 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ delay: index * 0.07 }}
              >
                <NavLink
                  to={item.path}
                  end={item.path === '/'}
                  onClick={closeMenu}
                >
                  {item.label}
                  <span>↗</span>
                </NavLink>
              </motion.div>
            ))}

            <div className="mobile-menu-actions">
              <Link to="/login" onClick={closeMenu}>Login to your account ↗</Link>
              <Link to="/register" onClick={closeMenu}>Join Rasoi Katta</Link>
            </div>
          </motion.nav>
        )}
      </AnimatePresence>
    </motion.header>
  )
}

export default Navbar

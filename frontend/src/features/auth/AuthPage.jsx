import {useState} from 'react'
import {Link, useNavigate, useSearchParams} from 'react-router-dom'
import nicheFlowLogo from '../../assets/nicheflow logo1.png'
import {
    requestPasswordReset,
    resetPassword,
    signIn,
    signUp,
} from './authDataSource'

const pageContent = {
    'sign-in': {
        heading: 'Welcome back',
        description: 'Sign in to pick up where you left off.',
        button: 'Sign in',
        fields: ['email', 'password'],
    },
    'sign-up': {
        heading: 'Create your account',
        description: 'Join your neighborhood and find something local.',
        button: 'Create account',
        fields: ['name', 'email', 'password'],
    },
    'forgot-password': {
        heading: 'Reset your password',
        description: 'Enter your email and we’ll help you get back in.',
        button: 'Send reset link',
        fields: ['email'],
    },
    'reset-password': {
        heading: 'Choose a new password',
        description: 'Choose a new password for your NicheFlow account.',
        button: 'Update password',
        fields: ['password', 'confirmPassword'],
    },
}

const fieldDetails = {
    name: {label: 'Name', type: 'text', autoComplete: 'name'},
    email: {label: 'Email', type: 'email', autoComplete: 'email'},
    password: {
        label: 'Password',
        type: 'password',
        autoComplete: 'new-password',
    },
    confirmPassword: {
        label: 'Confirm password',
        type: 'password',
        autoComplete: 'new-password',
    },
}

function AuthPage({mode}) {
    const [message, setMessage] = useState('')
    const [isSubmitting, setIsSubmitting] = useState(false)
    const navigate = useNavigate()
    const [searchParams] = useSearchParams()
    const content = pageContent[mode]

    async function handleSubmit(event) {
        event.preventDefault()
        setMessage('')

        if (mode === 'forgot-password') {
            const formData = new FormData(event.currentTarget)
            setIsSubmitting(true)
            try {
                await requestPasswordReset(formData.get('email'))
                setMessage(
                    'If an account exists for that email, we’ll email a reset link shortly.',
                )
            } catch (error) {
                setMessage(error.message)
            } finally {
                setIsSubmitting(false)
            }
            return
        }

        const formData = new FormData(event.currentTarget)
        const email = formData.get('email')
        const name = formData.get('name')
        const password = formData.get('password')
        const role = formData.get('role')

        if (mode === 'reset-password') {
            if (password !== formData.get('confirmPassword')) {
                setMessage('Passwords do not match.')
                return
            }
            const token = searchParams.get('token')
            if (!token) {
                setMessage('This password reset link is invalid or has expired.')
                return
            }
            setIsSubmitting(true)
            try {
                await resetPassword(token, password)
                setMessage('Your password has been updated. You can now sign in.')
                navigate('/reset-password', {replace: true})
            } catch (error) {
                setMessage(error.message)
            } finally {
                setIsSubmitting(false)
            }
            return
        }

        setIsSubmitting(true)

        try {
            if (mode === 'sign-in') {
                await signIn(email, password)
                navigate('/', {replace: true})
            } else {
                await signUp(name, email, password, role)
                setMessage(
                    `Your ${role === 'SUPPLIER' ? 'supplier' : 'customer'} account is ready. You can now sign in.`,
                )
            }
        } catch (error) {
            setMessage(error.message)
        } finally {
            setIsSubmitting(false)
        }
    }

    return (
        <div className="auth-page">
            <header className="auth-header">
                <Link className="auth-brand" to="/" aria-label="NicheFlow home">
                    <img className="brand-logo" src={nicheFlowLogo} alt="NicheFlow"/>
                </Link>
                <Link className="auth-back-link" to="/">Back to explore</Link>
            </header>

            <main className="auth-main">
                <section className="auth-card" aria-labelledby="auth-heading">
                    <p className="eyebrow">Welcome to NicheFlow</p>
                    <h1 id="auth-heading">{content.heading}</h1>
                    <p className="auth-description">{content.description}</p>
                    {mode !== 'sign-in' && (
                        <p className="auth-preview-note">
                            {mode === 'sign-up'
                                ? 'Choose customer to book listings or supplier to create and manage listings.'
                                : mode === 'forgot-password'
                                    ? 'We’ll email you a single-use link that expires after 30 minutes.'
                                    : 'The reset link expires after 30 minutes and can only be used once.'}
                        </p>
                    )}

                    <form className="auth-form" onSubmit={handleSubmit}>
                        {content.fields.map((field) => {
                            const details = fieldDetails[field]

                            return (
                                <label className="auth-field" key={field}>
                                    <span>{details.label}</span>
                                    <input
                                        type={details.type}
                                        name={field}
                                        required
                                        minLength={
                                            ['password', 'confirmPassword'].includes(field)
                                                ? 8
                                                : undefined
                                        }
                                        maxLength={
                                            ['password', 'confirmPassword'].includes(field)
                                                ? 72
                                                : field === 'name'
                                                    ? 120
                                                    : undefined
                                        }
                                        autoComplete={
                                            field === 'password' && mode === 'sign-in'
                                                ? 'current-password'
                                                : details.autoComplete
                                        }
                                    />
                                </label>
                            )
                        })}

                        {mode === 'sign-up' && (
                            <label className="auth-field">
                                <span>Account type</span>
                                <select name="role" defaultValue="CUSTOMER" required>
                                    <option value="CUSTOMER">Customer — book listings</option>
                                    <option value="SUPPLIER">Supplier — create listings</option>
                                </select>
                            </label>
                        )}

                        {mode === 'sign-in' && (
                            <Link className="auth-inline-link" to="/forgot-password">
                                Forgot password?
                            </Link>
                        )}

                        <button
                            className="auth-submit-button"
                            type="submit"
                            disabled={isSubmitting}
                        >
                            {isSubmitting ? 'Please wait…' : content.button}
                        </button>
                    </form>

                    {message && (
                        <p className="auth-status" role="status">
                            {message}
                        </p>
                    )}

                    {mode === 'sign-in' ? (
                        <p className="auth-switch">
                            New to NicheFlow? <Link to="/sign-up">Create an account</Link>
                        </p>
                    ) : mode === 'sign-up' ? (
                        <p className="auth-switch">
                            Already have an account? <Link to="/sign-in">Sign in</Link>
                        </p>
                    ) : mode === 'reset-password' ? (
                        <p className="auth-switch">
                            <Link to="/sign-in">Back to sign in</Link>
                        </p>
                    ) : (
                        <p className="auth-switch">
                            Remember your password? <Link to="/sign-in">Sign in</Link>
                        </p>
                    )}
                </section>
            </main>
        </div>
    )
}

export default AuthPage

import {afterEach, describe, expect, it, vi} from 'vitest'
import {
    getSession,
    requestPasswordReset,
    rejectIfUnauthorized,
    resetPassword,
    signIn,
    signOut,
    signUp,
} from './authDataSource'

describe('authentication data source', () => {
    afterEach(() => {
        localStorage.clear()
        vi.unstubAllGlobals()
    })

    it('sends credentials to login and stores the returned session', async () => {
        const session = {
            token: 'jwt.token',
            tokenType: 'Bearer',
            expiresInSeconds: 3600,
            user: {id: 2, email: 'person@example.com', role: 'CUSTOMER'},
        }
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => session,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(signIn('person@example.com', 'correct-horse'))
            .resolves.toEqual(session.user)
        expect(fetchMock).toHaveBeenCalledWith('/api/auth/login', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
                email: 'person@example.com',
                password: 'correct-horse',
            }),
        })
        expect(getSession()).toEqual(session)
    })

    it('returns the backend login error instead of storing a session', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: false,
            json: async () => ({detail: 'Invalid email or password.'}),
        }))

        await expect(signIn('person@example.com', 'wrong'))
            .rejects.toThrow('Invalid email or password.')
        expect(getSession()).toBeNull()
    })

    it('registers a customer account', async () => {
        const user = {
            id: 3, name: 'New User', email: 'new@example.com', role: 'CUSTOMER',
        }
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => user,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(signUp('New User', 'new@example.com', 'correct-horse'))
            .resolves.toEqual(user)
        expect(fetchMock).toHaveBeenCalledWith('/api/auth/register', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
                name: 'New User',
                email: 'new@example.com',
                password: 'correct-horse',
                role: 'CUSTOMER',
            }),
        })
        expect(getSession()).toBeNull()
    })

    it('registers supplier accounts when selected', async () => {
        const user = {
            id: 4, name: 'Supplier User', email: 'supplier@example.com',
            role: 'SUPPLIER',
        }
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => user,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(signUp(
            'Supplier User', 'supplier@example.com', 'correct-horse', 'SUPPLIER',
        ))
            .resolves.toEqual(user)
        expect(fetchMock).toHaveBeenCalledWith('/api/auth/register', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
                name: 'Supplier User',
                email: 'supplier@example.com',
                password: 'correct-horse',
                role: 'SUPPLIER',
            }),
        })
    })

    it('requests a password reset without storing a session', async () => {
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({detail: 'If an account exists, we sent a link.'}),
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(requestPasswordReset('person@example.com'))
            .resolves.toEqual({detail: 'If an account exists, we sent a link.'})
        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/password-reset/request',
            {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({email: 'person@example.com'}),
            },
        )
        expect(getSession()).toBeNull()
    })

    it('submits the token and new password to the reset endpoint', async () => {
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => null,
        })
        vi.stubGlobal('fetch', fetchMock)

        await resetPassword('one-time-token', 'new-password')

        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/password-reset/confirm',
            {
                method: 'POST',
                headers: {'Content-Type': 'application/json'},
                body: JSON.stringify({
                    token: 'one-time-token',
                    password: 'new-password',
                }),
            },
        )
    })

    it('does not send registration requests for unsupported roles', async () => {
        const fetchMock = vi.fn()
        vi.stubGlobal('fetch', fetchMock)

        await expect(signUp(
            'Admin User', 'admin@example.com', 'correct-horse', 'ADMIN',
        ))
            .rejects.toThrow('Choose a customer or supplier account.')
        expect(fetchMock).not.toHaveBeenCalled()
    })

    it('clears a stored session when signing out', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({
                token: 'jwt.token',
                user: {id: 2, email: 'person@example.com', role: 'CUSTOMER'},
            }),
        }))
        await signIn('person@example.com', 'correct-horse')

        signOut()

        expect(getSession()).toBeNull()
    })

    it('clears the session and throws a session-expired error on 401', () => {
        localStorage.setItem('nicheflow.session', JSON.stringify({
            token: 'jwt.token',
            user: {id: 2, email: 'person@example.com', role: 'CUSTOMER'},
        }))

        expect(() => rejectIfUnauthorized({status: 401})).toThrowError(
            expect.objectContaining({
                message: 'Your sign-in session expired or was rejected. Please sign in again.',
                status: 401,
            }),
        )
        expect(getSession()).toBeNull()
    })

    it('does nothing for a non-401 response', () => {
        localStorage.setItem('nicheflow.session', JSON.stringify({
            token: 'jwt.token',
            user: {id: 2, email: 'person@example.com', role: 'CUSTOMER'},
        }))

        expect(() => rejectIfUnauthorized({status: 200})).not.toThrow()
        expect(getSession()).not.toBeNull()
    })
})

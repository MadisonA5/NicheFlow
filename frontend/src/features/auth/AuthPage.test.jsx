import {fireEvent, render, screen, waitFor} from '@testing-library/react'
import {MemoryRouter, Route, Routes} from 'react-router-dom'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import AuthPage from './AuthPage'
import {resetPassword, requestPasswordReset, signUp} from './authDataSource'

vi.mock('./authDataSource', () => ({
    requestPasswordReset: vi.fn(),
    resetPassword: vi.fn(),
    signIn: vi.fn(),
    signUp: vi.fn(),
}))

describe('account registration', () => {
   beforeEach(() => {
       vi.clearAllMocks()
   })

   it('submits the supplied name with the registration details', async () => {
       signUp.mockResolvedValue({})
       render(
           <MemoryRouter initialEntries={['/sign-up']}>
               <Routes>
                   <Route
                       path="/sign-up"
                       element={<AuthPage mode="sign-up"/>}
                   />
               </Routes>
           </MemoryRouter>,
       )

       fireEvent.change(screen.getByLabelText('Name'), {
           target: {value: 'Ada Lovelace'},
       })
       fireEvent.change(screen.getByLabelText('Email'), {
           target: {value: 'ada@example.com'},
       })
       fireEvent.change(screen.getByLabelText('Password'), {
           target: {value: 'correct-horse'},
       })
       fireEvent.click(screen.getByRole('button', {name: 'Create account'}))

       await waitFor(() => {
           expect(signUp).toHaveBeenCalledWith(
               'Ada Lovelace', 'ada@example.com', 'correct-horse', 'CUSTOMER',
           )
       })
   })
})

describe('password reset page', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('requests a reset link from the entered email', async () => {
        requestPasswordReset.mockResolvedValue({})
        render(
            <MemoryRouter initialEntries={['/forgot-password']}>
                <Routes>
                    <Route
                        path="/forgot-password"
                        element={<AuthPage mode="forgot-password"/>}
                    />
                </Routes>
            </MemoryRouter>,
        )

        fireEvent.change(screen.getByLabelText('Email'), {
            target: {value: 'ada@example.com'},
        })
        fireEvent.click(screen.getByRole('button', {name: 'Send reset link'}))

        await waitFor(() => {
            expect(requestPasswordReset)
                .toHaveBeenCalledWith('ada@example.com')
        })
        expect(screen.getByRole('status').textContent)
            .toContain('If an account exists')
    })

    it('submits the token and matching new password from the email link', async () => {
        resetPassword.mockResolvedValue(null)
        render(
            <MemoryRouter
                initialEntries={['/reset-password?token=one-time-token']}
            >
                <Routes>
                    <Route
                        path="/reset-password"
                        element={<AuthPage mode="reset-password"/>}
                    />
                </Routes>
            </MemoryRouter>,
        )

        fireEvent.change(screen.getByLabelText('Password'), {
            target: {value: 'new-password'},
        })
        fireEvent.change(screen.getByLabelText('Confirm password'), {
            target: {value: 'new-password'},
        })
        fireEvent.click(screen.getByRole('button', {name: 'Update password'}))

        await waitFor(() => {
            expect(resetPassword)
                .toHaveBeenCalledWith('one-time-token', 'new-password')
        })
        expect(screen.getByRole('status').textContent)
            .toContain('Your password has been updated')
    })

    it('does not submit when the password confirmation differs', async () => {
        render(
            <MemoryRouter
                initialEntries={['/reset-password?token=one-time-token']}
            >
                <Routes>
                    <Route
                        path="/reset-password"
                        element={<AuthPage mode="reset-password"/>}
                    />
                </Routes>
            </MemoryRouter>,
        )

        fireEvent.change(screen.getByLabelText('Password'), {
            target: {value: 'new-password'},
        })
        fireEvent.change(screen.getByLabelText('Confirm password'), {
            target: {value: 'different-password'},
        })
        fireEvent.click(screen.getByRole('button', {name: 'Update password'}))

        await waitFor(() => {
            expect(screen.getByRole('status').textContent)
                .toBe('Passwords do not match.')
        })
        expect(resetPassword).not.toHaveBeenCalled()
    })
})

import {fireEvent, render, screen, waitFor, within} from '@testing-library/react'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {MemoryRouter, Route, Routes} from 'react-router-dom'
import AdminDashboard from './AdminDashboard'

function page(items, pageNumber = 0, totalPages = 1) {
    return {
        items,
        page: pageNumber,
        size: 20,
        totalElements: items.length,
        totalPages,
    }
}

function response(payload, status = 200) {
    return {
        ok: status >= 200 && status < 300,
        status,
        json: async () => payload,
    }
}

function setAdminSession(role = 'ADMIN') {
    localStorage.setItem('nicheflow.session', JSON.stringify({
        token: 'test-token',
        user: {id: 1, name: 'Site admin', email: 'admin@example.com', role},
    }))
}

function renderDashboard(path = '/admin') {
    return render(
        <MemoryRouter initialEntries={[path]}>
            <Routes>
                <Route path="/admin" element={<AdminDashboard/>}/>
                <Route path="/sign-in" element={<p>Sign in required</p>}/>
                <Route path="/" element={<p>Marketplace home</p>}/>
            </Routes>
        </MemoryRouter>,
    )
}

describe('AdminDashboard', () => {
    beforeEach(() => {
        localStorage.clear()
        vi.stubGlobal('fetch', vi.fn())
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        vi.restoreAllMocks()
    })

    it('redirects signed-out visitors and non-admins without requesting admin data', async () => {
        const fetch = vi.mocked(globalThis.fetch)
        renderDashboard()
        expect(await screen.findByText('Sign in required')).toBeInTheDocument()
        expect(fetch).not.toHaveBeenCalled()

        setAdminSession('CUSTOMER')
        renderDashboard()
        expect(await screen.findByText('Marketplace home')).toBeInTheDocument()
        expect(fetch).not.toHaveBeenCalled()
    })

    it('displays accounts and refreshes the page after confirmed deletion', async () => {
        setAdminSession()
        let currentPage = page([
            {id: 8, name: 'Alex Customer', email: 'alex@example.com', role: 'CUSTOMER'},
        ])
        const fetch = vi.mocked(globalThis.fetch).mockImplementation((url, options = {}) => {
            if (options.method === 'DELETE') {
                currentPage = page([])
                return Promise.resolve(response(null, 204))
            }
            return Promise.resolve(response(currentPage))
        })
        vi.spyOn(window, 'confirm').mockReturnValue(true)

        renderDashboard()

        expect(await screen.findByText('alex@example.com')).toBeInTheDocument()
        fireEvent.click(screen.getByRole('button', {name: 'Delete account for alex@example.com'}))

        expect(window.confirm).toHaveBeenCalledWith(expect.stringContaining('booking history retained'))
        await waitFor(() => expect(fetch).toHaveBeenCalledWith(
            '/api/admin/users/8',
            expect.objectContaining({method: 'DELETE'}),
        ))
        expect(await screen.findByText('No active accounts found.')).toBeInTheDocument()
    })

    it('cancels eligible bookings and hides cancellation actions after refresh', async () => {
        setAdminSession()
        let currentPage = page([
            {id: 14, listingId: 2, customerId: 3, startTime: '2031-02-01T10:00:00Z', endTime: '2031-02-01T11:00:00Z', status: 'PENDING'},
            {id: 15, listingId: 4, customerId: 5, startTime: '2031-02-02T10:00:00Z', endTime: '2031-02-02T11:00:00Z', status: 'COMPLETED'},
        ])
        const fetch = vi.mocked(globalThis.fetch).mockImplementation((url, options = {}) => {
            if (String(url).includes('/api/admin/bookings')) {
                return Promise.resolve(response(currentPage))
            }
            if (String(url) === '/api/bookings/14/cancel' && options.method === 'PUT') {
                currentPage = page(currentPage.items.map((booking) => (
                    booking.id === 14 ? {...booking, status: 'CANCELLED', refundAmount: '0.00'} : booking
                )))
                return Promise.resolve(response({id: 14, status: 'CANCELLED'}))
            }
            return Promise.resolve(response(null, 404))
        })
        vi.spyOn(window, 'confirm').mockReturnValue(true)

        renderDashboard()
        fireEvent.click(await screen.findByRole('button', {name: 'Bookings'}))

        const cancel = await screen.findByRole('button', {name: 'Cancel booking 14'})
        expect(screen.queryByRole('button', {name: 'Cancel booking 15'})).not.toBeInTheDocument()
        fireEvent.click(cancel)

        await waitFor(() => expect(fetch).toHaveBeenCalledWith(
            '/api/bookings/14/cancel',
            expect.objectContaining({method: 'PUT'}),
        ))
        expect(await screen.findByText('CANCELLED')).toBeInTheDocument()
        const row = screen.getByRole('row', {name: /14/})
        expect(within(row).queryByRole('button', {name: 'Cancel booking 14'})).not.toBeInTheDocument()
    })

    it('loads the selected account page and shows API errors', async () => {
        setAdminSession()
        const fetch = vi.mocked(globalThis.fetch).mockImplementation((url) => {
            if (String(url).includes('page=1')) {
                return Promise.resolve(response(page([
                    {id: 21, name: 'Second page account', email: 'page-two@example.com', role: 'SUPPLIER'},
                ], 1, 2)))
            }
            return Promise.resolve(response(page([
                {id: 20, name: 'First page account', email: 'page-one@example.com', role: 'CUSTOMER'},
            ], 0, 2)))
        })

        renderDashboard()
        expect(await screen.findByText('page-one@example.com')).toBeInTheDocument()
        fireEvent.click(screen.getByRole('button', {name: 'Next'}))
        expect(await screen.findByText('page-two@example.com')).toBeInTheDocument()
        expect(fetch).toHaveBeenCalledWith('/api/admin/users?page=1&size=20', expect.any(Object))

        fetch.mockResolvedValue(response({detail: 'Admin data unavailable'}, 503))
        fireEvent.click(screen.getByRole('button', {name: 'Bookings'}))
        expect(await screen.findByRole('alert')).toHaveTextContent('Admin data unavailable')
    })
})

import {fireEvent, render, screen, waitFor} from '@testing-library/react'
import {MemoryRouter, Route, Routes} from 'react-router-dom'
import {describe, expect, it, vi} from 'vitest'
import BookingPage from './BookingPage'
import {createBooking} from './bookingsDataSource'

vi.mock('./useListing', () => ({
    default: () => ({listing: {id: 1, price: 20, timeZone: 'UTC'},
        isLoading: false, loadError: ''}),
}))
vi.mock('./bookingsDataSource', () => ({
    createBooking: vi.fn().mockResolvedValue({status: 'PENDING'}),
    getUnavailablePeriods: vi.fn().mockResolvedValue([]),
}))
vi.mock('../auth/authDataSource', () => ({
    getSession: () => ({user: {role: 'CUSTOMER'}}),
}))

describe('BookingPage', () => {
    it('books a same-day interval at whole-hour times', async () => {
        render(
            <MemoryRouter initialEntries={['/listings/1/book']}>
                <Routes>
                    <Route path="/listings/:listingId/book" element={<BookingPage/>}/>
                </Routes>
            </MemoryRouter>,
        )
        const days = await screen.findAllByRole('button', {name: /^\d{4}-\d{2}-\d{2}/})
        const day = days.filter((button) => !button.disabled).at(-1)
        fireEvent.click(day)

        const checkIn = screen.getByLabelText(/^Check-in time/)
        const checkOut = screen.getByLabelText(/^Check-out time/)
        expect(checkOut).not.toBeDisabled()
        expect(checkIn).toHaveAttribute('step', '3600')
        expect(checkOut).toHaveAttribute('step', '3600')
        fireEvent.change(checkIn, {target: {value: '10:25'}})
        fireEvent.change(checkOut, {target: {value: '12:45'}})
        expect(checkIn).toHaveValue('10:00')
        expect(checkOut).toHaveValue('12:00')

        fireEvent.click(screen.getByRole('button', {name: 'Request booking'}))
        await waitFor(() => expect(createBooking).toHaveBeenCalledWith({
            listingId: 1,
            localStartTime: `${day.getAttribute('aria-label').slice(0, 10)}T10:00`,
            localEndTime: `${day.getAttribute('aria-label').slice(0, 10)}T12:00`,
        }))
    })
})
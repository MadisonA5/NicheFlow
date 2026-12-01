import {afterEach, describe, expect, it, vi} from 'vitest'
import {
    deleteListingPhoto,
    listListingPhotos,
    uploadListingPhoto,
} from './listingPhotosDataSource'
import {getSession} from '../auth/authDataSource'

describe('listing photo data source', () => {
    afterEach(() => {
        localStorage.clear()
        vi.unstubAllGlobals()
    })

    it('lists public photo URLs', async () => {
        const photos = [{id: 2, url: '/api/listings/4/photos/2'}]
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => photos,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(listListingPhotos(4)).resolves.toEqual(photos)
        expect(fetchMock).toHaveBeenCalledWith('/api/listings/4/photos')
    })

    it('does not clear a signed-in session when a public photo request is unauthorized', async () => {
        localStorage.setItem('nicheflow.session', JSON.stringify({
            token: 'supplier-token',
            user: {role: 'SUPPLIER'},
        }))
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: false,
            status: 401,
            json: async () => ({detail: 'Unauthorized'}),
        }))

        await expect(listListingPhotos(4))
            .rejects.toThrow('Unauthorized')
        expect(getSession()?.token).toBe('supplier-token')
    })

    it('uploads a file as multipart data with the supplier token', async () => {
        localStorage.setItem('nicheflow.session', JSON.stringify({
            token: 'supplier-token',
            user: {role: 'SUPPLIER'},
        }))
        const file = new File(['image'], 'photo.png', {type: 'image/png'})
        const photo = {id: 8, url: '/api/listings/4/photos/8'}
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => photo,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(uploadListingPhoto(4, file)).resolves.toEqual(photo)
        const [, options] = fetchMock.mock.calls[0]
        expect(options.method).toBe('POST')
        expect(options.headers).toEqual({Authorization: 'Bearer supplier-token'})
        expect(options.body).toBeInstanceOf(FormData)
        expect(options.body.get('photo')).toBe(file)
    })

    it('rejects uploads without a supplier session', async () => {
        const fetchMock = vi.fn()
        vi.stubGlobal('fetch', fetchMock)

        await expect(uploadListingPhoto(4, new File(['image'], 'photo.png')))
            .rejects.toThrow('Sign in with a supplier account')
        expect(fetchMock).not.toHaveBeenCalled()
    })

    it('deletes a supplier photo', async () => {
        localStorage.setItem('nicheflow.session', JSON.stringify({
            token: 'supplier-token',
            user: {role: 'SUPPLIER'},
        }))
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => null,
        })
        vi.stubGlobal('fetch', fetchMock)

        await deleteListingPhoto(4, 8)

        expect(fetchMock).toHaveBeenCalledWith(
            '/api/listings/4/photos/8',
            {
                method: 'DELETE',
                headers: {Authorization: 'Bearer supplier-token'},
            },
        )
    })
})

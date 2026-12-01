import {afterEach, describe, expect, it, vi} from 'vitest'
import {signIn} from '../auth/authDataSource'
import {getListing, getListings, searchListings} from './listingsDataSource'

describe('getListings', () => {
    afterEach(() => {
        localStorage.clear()
        vi.unstubAllGlobals()
    })

    it('loads the page of listings and adds presentation defaults', async () => {
        const apiListing = {
            id: 12,
            title: 'Kayak rental',
            category: 'SPORTS',
            price: 25,
            location: 'Calgary, AB',
            description: 'A comfortable bike for exploring local paths.',
            supplierId: 4,
            active: true,
        }
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({items: [apiListing]}),
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(getListings()).resolves.toEqual([
            {...apiListing, icon: '🚲', color: 'peach'},
        ])
        expect(fetchMock).toHaveBeenCalledWith('/api/listings', {
            headers: undefined,
        })
    })

    it('includes the saved bearer token when requesting listings', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({
                token: 'signed.jwt.token',
                user: {id: 5, email: 'person@example.com', role: 'CUSTOMER'},
            }),
        }))
        await signIn('person@example.com', 'correct-horse')

        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({items: []}),
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(getListings()).resolves.toEqual([])
        expect(fetchMock).toHaveBeenCalledWith('/api/listings', {
            headers: {Authorization: 'Bearer signed.jwt.token'},
        })
    })

    it('reports HTTP errors instead of returning sample listings', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: false,
            status: 503,
        }))

        await expect(getListings()).rejects.toThrow(
            'Listings request failed (503).',
        )
    })

    it('rejects an unexpected API response shape', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({content: []}),
        }))

        await expect(getListings()).rejects.toThrow(
            'Listings response was not in the expected format.',
        )
    })
})

describe('getListings across pages', () => {
    afterEach(() => {
        localStorage.clear()
        vi.unstubAllGlobals()
    })

    function listing(id) {
        return {
            id,
            title: `Listing ${id}`,
            category: 'Workspace',
            price: 10,
            location: 'Camrose',
            description: `Listing ${id}`,
            supplierId: 1,
            active: true,
        }
    }

    it('loads every page and returns all listings in order', async () => {
        const fetchMock = vi.fn((url) => {
            const page = url === '/api/listings' ? 0 : 1
            const ids = page === 0
                ? Array.from({length: 20}, (_, index) => index + 1)
                : [21]
            return Promise.resolve({
                ok: true,
                json: async () => ({
                    items: ids.map(listing),
                    page,
                    size: 20,
                    totalElements: 21,
                    totalPages: 2,
                }),
            })
        })
        vi.stubGlobal('fetch', fetchMock)

        const results = await getListings()

        expect(results).toHaveLength(21)
        expect(results.at(-1)).toMatchObject({id: 21, title: 'Listing 21'})
        expect(fetchMock).toHaveBeenCalledTimes(2)
        expect(fetchMock).toHaveBeenNthCalledWith(1, '/api/listings',
            {headers: undefined})
        expect(fetchMock).toHaveBeenNthCalledWith(2, '/api/listings?page=1',
            {headers: undefined})
    })

    it('makes one request when everything fits on the first page', async () => {
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            json: async () => ({items: [listing(1)], totalPages: 1}),
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(getListings()).resolves.toHaveLength(1)
        expect(fetchMock).toHaveBeenCalledTimes(1)
    })

    it('reports an error from a later page', async () => {
        vi.stubGlobal('fetch', vi.fn((url) => Promise.resolve(
            url === '/api/listings'
                ? {
                    ok: true,
                    json: async () => ({items: [listing(1)], totalPages: 2}),
                }
                : {ok: false, status: 500},
        )))

        await expect(getListings()).rejects.toThrow(
            'Listings request failed (500).')
    })
})

describe('getListing', () => {
    afterEach(() => {
        localStorage.clear()
        vi.unstubAllGlobals()
    })

    describe('searchListings', () => {
        afterEach(() => {
            localStorage.clear()
            vi.unstubAllGlobals()
        })

        it('sends filters and pagination to the API and maps returned listings', async () => {
            const apiListing = {
                id: 21,
                title: 'Garden studio',
                category: 'Workspace',
                price: 38,
                location: 'Calgary, AB',
                description: 'Quiet work space',
            }
            const fetchMock = vi.fn().mockResolvedValue({
                ok: true,
                json: async () => ({
                    items: [apiListing],
                    page: 2,
                    size: 10,
                    totalElements: 21,
                    totalPages: 3,
                }),
            })
            vi.stubGlobal('fetch', fetchMock)

            await expect(searchListings({
                keyword: 'garden',
                location: 'Calgary',
                category: 'Workspace',
                minPrice: '20',
                maxPrice: '50',
                sortBy: 'price-ascending',
            }, 2, 10)).resolves.toMatchObject({
                page: 2,
                size: 10,
                totalElements: 21,
                totalPages: 3,
                items: [{id: 21, icon: '🌿', color: 'sage'}],
            })
            expect(fetchMock).toHaveBeenCalledWith(
                '/api/listings?page=2&size=10&keyword=garden&location=Calgary&category=Workspace&minPrice=20&maxPrice=50&sortBy=price-ascending',
                {headers: undefined},
            )
        })

        it('rejects a response without pagination metadata', async () => {
            vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
                ok: true,
                json: async () => ({items: []}),
            }))

            await expect(searchListings({})).rejects.toThrow(
                'Listings response was not in the expected format.',
            )
        })
    })

    it('loads one listing by id and adds presentation defaults', async () => {
        const apiListing = {
            id: 21,
            title: 'Kayak rental',
            category: 'SPORTS',
            price: 25,
            location: 'Calgary, AB',
            description: 'A day on the river.',
            supplierId: 4,
            active: true,
        }
        const fetchMock = vi.fn().mockResolvedValue({
            ok: true,
            status: 200,
            json: async () => apiListing,
        })
        vi.stubGlobal('fetch', fetchMock)

        await expect(getListing('21')).resolves.toEqual(
            {...apiListing, icon: '🚲', color: 'peach'})
        expect(fetchMock).toHaveBeenCalledWith('/api/listings/21', {
            headers: undefined,
        })
    })

    it('returns null when the listing does not exist', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: false,
            status: 404,
            json: async () => ({}),
        }))

        await expect(getListing('99')).resolves.toBeNull()
    })

    it('reports other HTTP errors', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
            ok: false,
            status: 500,
            json: async () => ({}),
        }))

        await expect(getListing('21')).rejects.toThrow(
            'Listing request failed (500).')
    })
})

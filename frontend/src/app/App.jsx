import {useEffect, useState} from 'react'
import {BrowserRouter, Link, Navigate, Route, Routes} from 'react-router-dom'
import nicheFlowLogo from '../assets/nicheflow logo1.png'
import AuthPage from '../features/auth/AuthPage'
import {getSession, signOut} from '../features/auth/authDataSource'
import AccountPage from '../features/account/AccountPage'
import AdminDashboard from '../features/admin/AdminDashboard'
import BookingPage from '../features/listings/BookingPage'
import CreateListingPage from '../features/listings/CreateListingPage'
import ListingCard from '../features/listings/ListingCard'
import ListingDetailPage from '../features/listings/ListingDetailPage'
import {searchListings} from '../features/listings/listingsDataSource'
import SearchBar from '../features/search/SearchBar'
import '../styles/App.css'

function HomePage() {
    const [session, setSession] = useState(getSession)
    const [listings, setListings] = useState([])
    const [totalElements, setTotalElements] = useState(0)
    const [totalPages, setTotalPages] = useState(0)
    const [page, setPage] = useState(0)
    const [isLoading, setIsLoading] = useState(true)
    const [loadError, setLoadError] = useState('')
    const [search, setSearch] = useState({
        keyword: '',
        location: '',
        category: '',
        minPrice: '',
        maxPrice: '',
        sortBy: 'featured',
    })
    const [hasSearched, setHasSearched] = useState(false)
    const [searchResetKey, setSearchResetKey] = useState(0)
    const hasCustomizedResults =
        hasSearched ||
        search.category !== '' ||
        search.minPrice !== '' ||
        search.maxPrice !== '' ||
        search.sortBy !== 'featured'
    const activeCriteria = [
        search.keyword.trim(),
        search.location.trim(),
        search.category,
        search.minPrice !== '' ? `From $${search.minPrice}` : '',
        search.maxPrice !== '' ? `Up to $${search.maxPrice}` : '',
        search.sortBy === 'price-ascending'
            ? 'Price: low to high'
            : search.sortBy === 'price-descending'
                ? 'Price: high to low'
                : search.sortBy === 'title'
                    ? 'Name: A to Z'
                    : '',
    ].filter(Boolean)

    useEffect(() => {
        let isCurrent = true

        searchListings(search, page)
            .then((result) => {
                if (!isCurrent) return
                setListings(result.items)
                setTotalElements(result.totalElements)
                setTotalPages(result.totalPages)
            })
            .catch((error) => {
                if (isCurrent) {
                    setListings([])
                    setTotalElements(0)
                    setTotalPages(0)
                    setLoadError(error.message)
                }
            })
            .finally(() => {
                if (isCurrent) setIsLoading(false)
            })

        return () => {
            isCurrent = false
        }
    }, [search, page])

    function prepareSearch() {
        setIsLoading(true)
        setLoadError('')
    }

    function handleSearch(searchCriteria) {
        prepareSearch()
        setSearch((currentSearch) => ({
            ...currentSearch,
            keyword: searchCriteria.keyword,
            location: searchCriteria.location,
        }))
        setPage(0)
        setHasSearched(true)
    }

    function handleFilterChange(event) {
        const {name, value} = event.target
        prepareSearch()
        setSearch((currentSearch) => ({...currentSearch, [name]: value}))
        setPage(0)
        setHasSearched(true)
    }

    function clearFilters() {
        prepareSearch()
        setSearch({
            keyword: '',
            location: '',
            category: '',
            minPrice: '',
            maxPrice: '',
            sortBy: 'featured',
        })
        setPage(0)
        setHasSearched(false)
        setSearchResetKey((key) => key + 1)
    }

    function changePage(nextPage) {
        prepareSearch()
        setPage(nextPage)
    }

    return (
        <>
            <header className="site-header">
                <Link className="brand" to="/" aria-label="NicheFlow home">
                    <img className="brand-logo" src={nicheFlowLogo} alt="NicheFlow"/>
                </Link>

                <nav className="main-nav" aria-label="Main navigation">
                    <a href="#listings">Explore</a>
                    <a href="#how-it-works">How it works</a>
                </nav>

                <div className="header-actions">
                    {session ? (
                        <>
                            {session.user.role === 'SUPPLIER' && (
                                <Link className="sign-in-button header-action-primary" to="/listings/new">
                                    Create listing
                                </Link>
                            )}
                            {session.user.role === 'ADMIN' && (
                                <Link className="sign-in-button header-action-primary" to="/admin">
                                    Admin dashboard
                                </Link>
                            )}
                            <Link className="sign-in-button header-action-secondary" to="/account">
                                My account
                            </Link>
                            <button
                                className="sign-in-button header-action-secondary"
                                type="button"
                                onClick={() => {
                                    signOut()
                                    setSession(null)
                                }}
                            >
                                Sign out
                            </button>
                        </>
                    ) : (
                        <Link className="sign-in-button header-action-primary" to="/sign-in">
                            Sign in
                        </Link>
                    )}
                </div>
            </header>

            <main>
                <section className="welcome-section" aria-labelledby="welcome-heading">
                    <p className="eyebrow">Make room for something local</p>
                    <h1 id="welcome-heading">Find your next favorite place.</h1>
                    <p className="welcome-copy">
                        Discover unique spaces, services, and things to do in your
                        neighborhood.
                    </p>

                    <SearchBar key={searchResetKey} onSearch={handleSearch}/>
                </section>

                <section className="listings-section" id="listings">
                    <div className="section-heading">
                        <div>
                            <p className="eyebrow">Picked for your area</p>
                            <h2>Explore local finds</h2>
                        </div>
                        {hasCustomizedResults && (
                            <button
                                className="text-link clear-filters-button"
                                type="button"
                                onClick={clearFilters}
                            >
                                Clear filters
                            </button>
                        )}
                    </div>

                    <div
                        className="listing-controls"
                        role="group"
                        aria-label="Filter and sort listings"
                    >
                        <label>
                            <span>Category</span>
                            <select
                                name="category"
                                value={search.category}
                                onChange={handleFilterChange}
                            >
                                <option value="">All categories</option>
                                {['Workspace', 'Outdoor', 'Events', 'Services', 'Other']
                                    .map((category) => (
                                        <option key={category} value={category}>{category}</option>
                                    ))}
                            </select>
                        </label>
                        <label>
                            <span>Minimum price per hour</span>
                            <input
                                name="minPrice"
                                type="number"
                                min="0"
                                step="0.01"
                                placeholder="Any price"
                                value={search.minPrice}
                                onChange={handleFilterChange}
                            />
                        </label>
                        <label>
                            <span>Maximum price per hour</span>
                            <input
                                name="maxPrice"
                                type="number"
                                min="0"
                                step="0.01"
                                placeholder="Any price"
                                value={search.maxPrice}
                                onChange={handleFilterChange}
                            />
                        </label>
                        <label>
                            <span>Sort by</span>
                            <select
                                name="sortBy"
                                value={search.sortBy}
                                onChange={handleFilterChange}
                            >
                                <option value="featured">Featured</option>
                                <option value="price-ascending">Price: low to high</option>
                                <option value="price-descending">Price: high to low</option>
                                <option value="title">Name: A to Z</option>
                            </select>
                        </label>
                    </div>

                    {activeCriteria.length > 0 && (
                        <p className="active-search-criteria">
                            Showing results for: {activeCriteria.join(' · ')}
                        </p>
                    )}

                    {hasCustomizedResults && !isLoading && !loadError && (
                        <p className="search-result-count" aria-live="polite">
                            {totalElements}{' '}
                            {totalElements === 1 ? 'listing' : 'listings'} found
                        </p>
                    )}
                    {isLoading ? (
                        <p className="empty-results" role="status">Loading listings…</p>
                    ) : loadError ? (
                        <p className="empty-results" role="alert">{loadError}</p>
                    ) : listings.length > 0 ? (
                        <div className="listing-grid">
                            {listings.map((listing) => (
                                <ListingCard key={listing.id} listing={listing}/>
                            ))}
                        </div>
                    ) : (
                        <p className="empty-results" role="status">
                            No listings match your search. Try different keywords or location.
                        </p>
                    )}
                    {!isLoading && !loadError && totalPages > 1 && (
                        <nav className="listing-pagination" aria-label="Listing pages">
                            <button
                                type="button"
                                disabled={page === 0}
                                onClick={() => changePage(page - 1)}
                            >
                                Previous
                            </button>
                            <span>Page {page + 1} of {totalPages}</span>
                            <button
                                type="button"
                                disabled={page + 1 >= totalPages}
                                onClick={() => changePage(page + 1)}
                            >
                                Next
                            </button>
                        </nav>
                    )}
                </section>

                <section className="how-it-works" id="how-it-works">
                    <p className="eyebrow">A little more local</p>
                    <h2>Good things are closer than you think.</h2>
                    <p>
                        NicheFlow brings neighbors together to share useful spaces,
                        services, and experiences.
                    </p>
                </section>
            </main>

            <footer className="site-footer">
                <span className="brand brand-footer">
                    <img className="brand-logo" src={nicheFlowLogo} alt="NicheFlow"/>
                </span>
                <p>Find it nearby. Make it yours.</p>
            </footer>
        </>
    )
}

function App() {
    return (
        <BrowserRouter>
            <Routes>
                <Route path="/" element={<HomePage/>}/>
                <Route path="/sign-in" element={<AuthPage mode="sign-in"/>}/>
                <Route path="/sign-up" element={<AuthPage mode="sign-up"/>}/>
                <Route path="/forgot-password" element={<AuthPage mode="forgot-password"/>}/>
                <Route path="/reset-password" element={<AuthPage mode="reset-password"/>}/>
                <Route path="/account" element={<AccountPage/>}/>
                <Route path="/admin" element={<AdminDashboard/>}/>
                <Route path="/listings/new" element={<CreateListingPage/>}/>
                <Route path="/listings/:listingId" element={<ListingDetailPage/>}/>
                <Route path="/listings/:listingId/book" element={<BookingPage/>}/>
                <Route path="*" element={<Navigate to="/" replace/>}/>
            </Routes>
        </BrowserRouter>
    )
}

export default App

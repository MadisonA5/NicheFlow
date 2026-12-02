import {useEffect, useState} from 'react'
import {Link} from 'react-router-dom'
import {listListingPhotos} from './listingPhotosDataSource'

function ListingCard({listing}) {
    const [photoUrl, setPhotoUrl] = useState('')

    useEffect(() => {
        let isCurrent = true
        listListingPhotos(listing.id)
            .then((photos) => {
                if (isCurrent && photos.length > 0) setPhotoUrl(photos[0].url)
            })
            .catch(() => {
                if (isCurrent) setPhotoUrl('')
            })
        return () => {
            isCurrent = false
        }
    }, [listing.id])

    return (
        <article className="listing-card">
            {photoUrl ? (
                <img
                    className="listing-art listing-card-photo"
                    src={photoUrl}
                    alt={listing.title}
                />
            ) : (
                <div className={`listing-art ${listing.color}`} aria-hidden="true">
                    <span>{listing.icon}</span>
                    <span className="art-sparkle">✳</span>
                </div>
            )}
            <div className="listing-details">
                <p className="listing-category">{listing.category}</p>
                <h3>
                    <Link to={`/listings/${listing.id}`}>{listing.title}</Link>
                </h3>
                <p className="listing-location">{listing.location}</p>
                <p className="listing-rating">
                    {listing.averageRating != null
                        ? `★ ${listing.averageRating.toFixed(1)} (${listing.reviewCount} reviews)`
                        : 'No reviews yet'}
                </p>
                <p className="listing-price">
                    <strong>${listing.price}</strong> / hour
                </p>
                <Link className="view-listing-link" to={`/listings/${listing.id}`}>
                    View details
                </Link>
            </div>
        </article>
    )
}

export default ListingCard

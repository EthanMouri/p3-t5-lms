import './PromoCard.css';

export default function PromoCard({onCreate}: {onCreate: () => void}){
    return(
        <article className = "promo-card">
            <div className = "promo-art" aria-hidden>
                <span /> <span /> <span />
            </div>
            
            <h3>Learn Something New</h3>
            <p>Add new courses</p>
            <button className = "btn btn-primary" onClick={onCreate}>Explore</button>
        </article>
    );
}
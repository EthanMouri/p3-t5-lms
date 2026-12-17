import { LuChevronLeft, LuChevronRight } from 'react-icons/lu';
import './Pagination.css';

interface Props{
    page: number;
    totalPages: number;
    onChange: (page: number) => void;
}

function pageList(page: number, total: number): (number | '...')[]{
    if(total <= 6) return Array.from({length: total}, (_, i) => i + 1);
    const pages = new Set([1, total, page - 1, page, page + 1]);
    const sorted = [...pages].filter((p) => p >= 1 && p <= total).sort((a, b) => a - b);
    const out: (number | '...')[] = [];
    sorted.forEach((p, i) => {
        if(i > 0 && p - sorted[i - 1] > 1) out.push('...');
        out.push(p);
    });

    return out;
}

export default function Pagination({page, totalPages, onChange}: Props){
    return (
        <nav className = "pagination" aria-label = "Pagination">
            <button className = "pgn-btn" disabled = {page === 1} onClick = {() => onChange(page - 1)} aria-label = "Previous page">
                <LuChevronLeft />
            </button>

            {pageList(page, totalPages).map((p, i) => 
                p === '...' ? (<span key = {`gap-${i}`} className = "page-gap">...</span>
                ) : (
                    <button
                        key = {p}
                        className = {`page-btn ${p === page ? 'is-active' : ''}`}
                        onClick={() => onChange(p)}
                        aria-current={p === page ? 'page' : undefined}
                    >{p}</button>
                ),
            )}

            <button className="page-btn" disabled={page === totalPages} onClick={() => onChange(page + 1)} aria-label="Next page">
                <LuChevronRight />
            </button>
        </nav>
    )
}
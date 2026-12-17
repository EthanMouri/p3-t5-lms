
import education from "../assets/education.png";
import Logo from "../assets/LMS.png";
import { Link } from "react-router";

function About() {
    return (
        <div className="min-h-screen w-full bg-slate-50 flex justify-center">

            <div className="bg-white w-full min-h-screen max-w-7xl flex flex-col px-8">

                <nav className="w-full h-20 flex items-center justify-between border-b border-gray-200">

                    <Link to="/" className="flex items-center">
                        <img
                            src={Logo}
                            alt="LMS Logo"
                            className="h-12 w-auto object-contain"
                        />
                    </Link>

                    <div className="hidden md:flex items-center gap-8 text-gray-600 font-medium">
                        <a href="#home" className="hover:text-blue-600 transition">
                            Home
                        </a>

                        <a href="#features" className="hover:text-blue-600 transition">
                            Features
                        </a>

                        <a
                            href="https://github.com/ttbr225/p2-t5-lms"
                            target="_blank"
                            rel="noopener noreferrer"
                            className="hover:text-blue-600 transition"
                        >
                            GitHub ↗
                        </a>
                    </div>

                    <div className="flex items-center gap-3">
                        <Link
                            to="/login"
                            className="text-gray-700 font-medium hover:text-blue-600 transition"
                        >
                            Login
                        </Link>

                        <Link
                            to="/register"
                            className="rounded-lg bg-[#006494] px-5 py-2 text-white shadow-md transition hover:bg-[#003554]"
                        >
                            Get Started
                        </Link>
                    </div>

                </nav>

                <main
                    id="home"
                    className="flex flex-1 flex-col md:flex-row items-center justify-around gap-12 py-16"
                >
                    <div className="md:w-1/3 flex justify-center">
                        <img
                            src={education}
                            alt="Education illustration"
                            className="rounded-xl w-full max-w-md"
                        />
                    </div>

                    <div className="md:w-1/2 flex flex-col items-start gap-6">
                        <h1 className="text-5xl font-bold text-gray-900">
                            Learn without limits.
                            <span className="text-transparent bg-clip-text bg-linear-to-br from-[#00A6FB] to-[#003554]">
                                {" "}Teach with purpose.
                            </span>
                        </h1>

                        <p className="text-lg text-gray-600 leading-relaxed">
                            Discover a better way to manage your education.
                            Connect with instructors, explore courses, complete
                            assessments, and track your learning journey.
                            Everything you need to succeed, all in one place.
                        </p>

                        <div className="flex gap-4">
                            <Link
                                to="/register"
                                className="rounded-lg bg-[#006494] px-5 py-2 text-white shadow-md transition hover:bg-[#003554] inline-flex items-center justify-center"
                            >
                                Get Started
                            </Link>

                            <Link
                                to="/login"
                                className="border border-gray-300 text-gray-700 px-6 py-3 rounded-lg font-semibold hover:bg-gray-100 transition"
                            >
                                Welcome Back
                            </Link>
                        </div>
                    </div>
                </main>

                <section id="features" className="py-16 border-t border-gray-200">
                    <h2 className="text-3xl font-bold text-center mb-10">
                        Everything you need to succeed
                    </h2>

                    <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
                        <div className="p-6 rounded-xl bg-slate-50">
                            <h3 className="text-xl font-semibold mb-3">
                                Course Management
                            </h3>
                            <p className="text-gray-600">
                                Explore courses, access learning materials,
                                and stay organized.
                            </p>
                        </div>

                        <div className="p-6 rounded-xl bg-slate-50">
                            <h3 className="text-xl font-semibold mb-3">
                                Assessments
                            </h3>
                            <p className="text-gray-600">
                                Complete assessments and monitor your
                                academic progress.
                            </p>
                        </div>

                        <div className="p-6 rounded-xl bg-slate-50">
                            <h3 className="text-xl font-semibold mb-3">
                                Student Feedback
                            </h3>
                            <p className="text-gray-600">
                                Share experiences and connect through
                                meaningful course reviews.
                            </p>
                        </div>
                    </div>
                </section>

                <footer className="border-t border-gray-200 py-6 flex justify-between items-center text-sm text-gray-500">
                    <p>© 2026 LMS. All rights reserved.</p>

                    <a
                        href="https://github.com/ttbr225/p2-t5-lms"
                        target="_blank"
                        rel="noopener noreferrer"
                        className="hover:text-blue-600 transition"
                    >
                        View Project on GitHub ↗
                    </a>
                </footer>

            </div>
        </div>
    );
}

export default About;

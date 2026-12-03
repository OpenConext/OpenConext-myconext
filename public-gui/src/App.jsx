import "./App.scss";
import {Navigate, Route, Routes, useLocation} from "react-router";
import {Home} from "./routes/Home.jsx";
import {About} from "./routes/About.jsx";
import {Support} from "./routes/Support.jsx";
import NotFound from "./routes/NotFound.jsx";
import {Header} from "./components/Header.jsx";
import {Footer} from "./components/Footer.jsx";
import {useEffect} from "react";
import {useAppStore} from "./stores/AppStore.js";
import {MobileNavigation} from "./routes/MobileNavigation.jsx";
import {Terms} from "./routes/Terms.jsx";
import {Privacy} from "./routes/Privacy.jsx";
import {InstallApp} from "./routes/InstallApp.jsx";
import {TiqrAuth} from "./routes/TiqrAuth.jsx";
import {ServiceDesk} from "./routes/ServiceDesk.jsx";
import {Verify} from "./routes/Verify.jsx";

function App() {

    const currentLocation = useLocation();

    useEffect(() => {
        fetch("/config")
            .then(response => {
                if (!response.ok) {
                    throw new Error(`GET /config failed: ${response.status}`);
                }
                return response.json();
            })
            .then(config => {
                useAppStore.setState(() => ({
                    config: {
                        accountBaseUrl: config.accountBaseUrl,
                        myconextBaseUrl: config.myconextBaseUrl,
                        supportedLanguages: config.supportedLanguages ?? "en,nl"
                    }
                }));
            })
            .catch(error => {
                console.error("Unable to load config, falling back to host derived URLs", error);
                const host = window.location.host;
                useAppStore.setState(() => ({
                    config: {
                        accountBaseUrl: `https://login.${host}`,
                        myconextBaseUrl: `https://mijn.${host}`,
                        supportedLanguages: "en,nl"
                    }
                }));
            });
    }, []);

    return (
        <div className="eduid">
            <div className="container">
                <Header currentLocation={currentLocation}/>
                <div className="router-container">
                    {/* First child should be the Route component. CSS targets this to vertically flex-grow the container */}
                    <Routes>
                        <Route path="/" element={<Navigate replace to="home"/>}/>
                        <Route path="/tiqrauth/*" element={<TiqrAuth/>}/>
                        <Route path="/home" element={<Home/>}/>
                        <Route path="/about" element={<About/>}/>
                        <Route path="/nav" element={<MobileNavigation/>}/>
                        <Route path="/support" element={<Support/>}/>
                        <Route path="/privacy" element={<Privacy/>}/>
                        <Route path="/terms" element={<Terms/>}/>
                        <Route path="/install-app" element={<InstallApp/>}/>
                        <Route path="/servicedesk" element={<ServiceDesk/>}/>
                        <Route path="/servicedesk-en" element={<ServiceDesk/>}/>
                        <Route path="/verify" element={<Verify/>}/>
                        <Route path="*" element={<NotFound/>}/>
                    </Routes>
                </div>
                <Footer/>
            </div>
        </div>);
}

export default App

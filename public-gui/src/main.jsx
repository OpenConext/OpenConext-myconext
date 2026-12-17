import {StrictMode} from 'react'
import {createRoot} from 'react-dom/client'
import '@surfnet/curve-react/styles.css';
import './index.scss'
import App from './App.jsx'
import {BrowserRouter, Route, Routes} from "react-router";

createRoot(document.getElementById('root')).render(
    <StrictMode>
        <BrowserRouter>
            <Routes>
                <Route path="/*" element={<App/>}/>
            </Routes>
        </BrowserRouter>
    </StrictMode>
)

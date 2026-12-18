import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource-variable/dm-sans'
import '@fontsource-variable/noto-sans-telugu'
import './styles.css'
import App from './app/App'

createRoot(document.getElementById('root')!).render(<BrowserRouter><App /></BrowserRouter>)

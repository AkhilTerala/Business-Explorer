import { Link, Route, Routes } from 'react-router-dom'
import { Accounts, AccountPage, AuditPage } from '../features/admin/Accounts'
import { ReportCase } from '../features/admin/ReportCase'
import { Reports } from '../features/admin/Reports'
import { Dashboard } from '../features/admin/Dashboard'
import { Pipeline, Receipt, Updates } from '../features/applications/Tracking'
import { PersonalPages, Saved } from '../features/discovery/Saved'
import { SignIn } from '../features/identity/SignIn'
import { ProfilePage } from '../features/identity/ProfilePage'
import { Moderation, ModerationQueue } from '../features/opportunities/Moderation'
import { NewListing } from '../features/opportunities/Editor'
import { ManageListing } from '../features/opportunities/Listings'
import { Workspace } from '../features/businesses/Workspace'
import { Businesses, BusinessForm, OwnerDetail } from '../features/businesses/Owner'
import { ReviewQueue, ReviewPage } from '../features/businesses/Reviewer'

export default function AccountRoutes() {
  return <Routes>
    <Route path="/sign-in" element={<SignIn/>}/>
    <Route path="/profile" element={<ProfilePage/>}/>
    <Route element={<PersonalPages/>}>
      <Route path="/applications" element={<Pipeline/>}/>
      <Route path="/applications/:id" element={<Receipt/>}/>
      <Route path="/updates" element={<Updates/>}/>
      <Route path="/owner/listings/:id/applicants" element={<Pipeline/>}/>
      <Route path="/reports" element={<Reports/>}/>
      <Route path="/saved" element={<Saved/>}/>
    </Route>
    <Route element={<Workspace/>}>
      <Route path="/owner" element={<Businesses/>}/>
      <Route path="/owner/new" element={<BusinessForm/>}/>
      <Route path="/owner/:id/new" element={<NewListing/>}/>
      <Route path="/owner/listings/:id" element={<ManageListing/>}/>
      <Route path="/owner/:id" element={<OwnerDetail/>}/>
      <Route path="/review/listings" element={<ModerationQueue/>}/>
      <Route path="/review/listings/:id" element={<Moderation/>}/>
      <Route path="/review/reports" element={<Reports staff/>}/>
      <Route path="/review/reports/:id" element={<ReportCase/>}/>
      <Route path="/review/accounts" element={<Accounts/>}/>
      <Route path="/review/accounts/:id" element={<AccountPage/>}/>
      <Route path="/review/audit" element={<AuditPage/>}/>
      <Route path="/review/dashboard" element={<Dashboard/>}/>
      <Route path="/review" element={<ReviewQueue/>}/>
      <Route path="/review/:id" element={<ReviewPage/>}/>
    </Route>
    <Route path="*" element={<Link className="wrap back" to="/">← Explore Business</Link>}/>
  </Routes>
}

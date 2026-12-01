package com.example.smartcard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment
import com.example.smartcard.ui.account.LiveAccountController
import com.example.smartcard.ui.approvals.LiveApprovalController
import com.example.smartcard.ui.backend.LiveBackendToolsController
import com.example.smartcard.ui.deployments.LiveDeploymentController
import com.example.smartcard.ui.quota.LiveQuotaController
import com.example.smartcard.ui.releases.LiveReleaseController
import com.example.smartcard.ui.workspace.LiveWorkspaceBinding

/** Both flavors inflate and bind exactly the same screens and ViewModels. */
abstract class ReleasePassFragment(private val destination: String) : Fragment() {
    private val tools = if (destination in setOf("backend_tools", "enrollment")) LiveBackendToolsController(this, destination) else null
    private val account = if (tools == null && destination in LiveAccountController.routes) LiveAccountController(this, destination) else null
    private val deployment = if (destination in LiveDeploymentController.routes) LiveDeploymentController(this, destination) else null
    private val quota = if (destination in LiveQuotaController.routes) LiveQuotaController(this, destination) else null
    private val approval = if (destination in LiveApprovalController.routes) LiveApprovalController(this, destination) else null
    private val release = if (destination in LiveReleaseController.routes) LiveReleaseController(this, destination) else null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(AppScreens.screens.getValue(destination).layout, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        when {
            tools != null -> tools.bind(view)
            account != null -> account.bind(view)
            deployment != null -> deployment.bind(view)
            quota != null -> quota.bind(view)
            approval != null -> approval.bind(view)
            release != null -> release.bind(view)
            destination in setOf("home", "more") -> LiveWorkspaceBinding.bind(this, view)
        }
    }

    override fun onStop() {
        for (id in listOf(R.id.pin_old, R.id.pin_new, R.id.pin_confirm, R.id.approval_auth_pin, R.id.approval_decision_pin, R.id.approval_pairing))
            view?.findViewById<EditText>(id)?.text?.clear()
        super.onStop()
    }
}

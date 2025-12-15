/*
 * This file is part of Grocy Android.
 *
 * Grocy Android is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Grocy Android is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Grocy Android. If not, see http://www.gnu.org/licenses/.
 *
 * Copyright (c) 2020-2024 by Patrick Zedler and Dominic Zedler
 * Copyright (c) 2024-2025 by Patrick Zedler
 */

package eu.vobar.grocy.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import java.util.List;
import eu.vobar.grocy.Constants;
import eu.vobar.grocy.Constants.ACTION;
import eu.vobar.grocy.Constants.ARGUMENT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.activity.MainActivity;
import eu.vobar.grocy.adapter.MasterPlaceholderAdapter;
import eu.vobar.grocy.adapter.StoredPurchaseAdapter;
import eu.vobar.grocy.adapter.StoredPurchaseAdapter.PendingPurchaseAdapterListener;
import eu.vobar.grocy.databinding.FragmentStoredPurchasesBinding;
import eu.vobar.grocy.model.BottomSheetEvent;
import eu.vobar.grocy.model.Event;
import eu.vobar.grocy.model.GroupedListItem;
import eu.vobar.grocy.model.PendingProduct;
import eu.vobar.grocy.model.PendingProductBarcode;
import eu.vobar.grocy.model.Product;
import eu.vobar.grocy.model.SnackbarMessage;
import eu.vobar.grocy.model.StoredPurchase;
import eu.vobar.grocy.util.ClickUtil;
import eu.vobar.grocy.viewmodel.StoredPurchasesViewModel;

public class StoredPurchasesFragment extends BaseFragment
    implements PendingPurchaseAdapterListener {

  private final static String TAG = StoredPurchasesFragment.class.getSimpleName();

  private MainActivity activity;
  private ClickUtil clickUtil;
  private FragmentStoredPurchasesBinding binding;
  private StoredPurchasesViewModel viewModel;

  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      ViewGroup container,
      Bundle savedInstanceState
  ) {
    binding = FragmentStoredPurchasesBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();

    if (binding != null) {
      binding.recycler.animate().cancel();
      binding = null;
    }
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    activity = (MainActivity) requireActivity();
    clickUtil = new ClickUtil();
    viewModel = new ViewModelProvider(this).get(StoredPurchasesViewModel.class);

    binding.setFragment(this);
    binding.setActivity(activity);
    binding.setViewModel(viewModel);
    binding.setLifecycleOwner(getViewLifecycleOwner());
    binding.setClickUtil(clickUtil);

    viewModel.getDisplayedItemsLive().observe(getViewLifecycleOwner(), items -> {
      if (items == null) {
        return;
      }
      if (binding.recycler.getAdapter() instanceof StoredPurchaseAdapter) {
        ((StoredPurchaseAdapter) binding.recycler.getAdapter()).updateData(items);
      } else {
        binding.recycler.setAdapter(new StoredPurchaseAdapter(
            requireContext(),
            items,
            viewModel.getProductBarcodeHashMap(),
            this
        ));
        binding.recycler.scheduleLayoutAnimation();
      }
    });

    viewModel.getEventHandler().observeEvent(getViewLifecycleOwner(), event -> {
      if (event.getType() == Event.SNACKBAR_MESSAGE) {
        activity.showSnackbar(
            ((SnackbarMessage) event).getSnackbar(activity.binding.coordinatorMain)
        );
      } else if (event.getType() == Event.BOTTOM_SHEET) {
        BottomSheetEvent bottomSheetEvent = (BottomSheetEvent) event;
        activity.showBottomSheet(bottomSheetEvent.getBottomSheet(), event.getBundle());
      }
    });

    Integer pendingProductId = (Integer) getFromThisDestinationNow(ARGUMENT.PENDING_PRODUCT_ID);
    Integer productId = (Integer) getFromThisDestinationNow(ARGUMENT.PRODUCT_ID);
    if (pendingProductId != null && productId != null) {
      // after user created product the saved state args contain old pending product id and new
      // product id.
      removeForThisDestination(ARGUMENT.PENDING_PRODUCT_ID);
      removeForThisDestination(ARGUMENT.PRODUCT_ID);
      viewModel.setQueueEmptyAction(
          () -> viewModel.setPendingProductNameToOnlineProductName(pendingProductId, productId)
      );
    }

    // INITIALIZE VIEWS

    binding.back.setOnClickListener(v -> activity.performOnBackPressed());

    binding.recycler.setLayoutManager(
        new LinearLayoutManager(activity, LinearLayoutManager.VERTICAL, false)
    );
    binding.recycler.setItemAnimator(new DefaultItemAnimator());
    binding.recycler.setAdapter(new MasterPlaceholderAdapter());

    if (savedInstanceState == null) {
      viewModel.loadFromDatabase(true);
    }

    // UPDATE UI

    activity.getScrollBehavior().setNestedOverScrollFixEnabled(true);
    /*activity.getScrollBehavior().setUpScroll(
        binding.appBar, false, binding.recycler, true, true
    );*/
    activity.getScrollBehavior().setBottomBarVisibility(true);
    activity.updateBottomAppBar(false, R.menu.menu_empty, null);
  }

  public void clearInputFocus() {
    activity.hideKeyboard();
    binding.dummyFocusView.requestFocus();
  }

  @Override
  public void onItemRowClicked(GroupedListItem item) {
    if (clickUtil.isDisabled()) {
      return;
    }
    if (item instanceof PendingProduct) {
      String barcodeIds = null;
      List<PendingProductBarcode> barcodes = viewModel.getProductBarcodeHashMap()
          .get(((PendingProduct) item).getId());
      if (barcodes != null) {
        StringBuilder arrayString = new StringBuilder();
        for (int i=0; i<barcodes.size(); i++) {
          arrayString.append(barcodes.get(i).getId());
          if (i < barcodes.size() - 1) {
            arrayString.append(",");
          }
        }
        barcodeIds = arrayString.toString();
      }
      navigateDeepLinkHorizontally(R.string.deep_link_masterProductFragment,
          new MasterProductFragmentArgs.Builder(Constants.ACTION.CREATE)
              .setProductName(((PendingProduct) item).getName())
              .setPendingProductId(String.valueOf(((PendingProduct) item).getId()))
              .setPendingProductBarcodes(barcodeIds)
              .build().toBundle());
    } else if (item instanceof Product) {
      navigateDeepLinkHorizontally(R.string.deep_link_masterProductFragment,
          new MasterProductFragmentArgs.Builder(ACTION.EDIT)
              .setProductId(String.valueOf(((Product) item).getId()))
              .setPendingProductId(String.valueOf(((Product) item).getPendingProductId()))
              .build().toBundle());
    } else if (item instanceof StoredPurchase) {
      activity.navUtil.navigate(
          StoredPurchasesFragmentDirections
              .actionStoredPurchasesFragmentToPurchaseFragment()
              .setStoredPurchaseId(String.valueOf(((StoredPurchase) item).getId()))
      );
    }

  }

  @Override
  public void updateConnectivity(boolean online) {
    if (!online == viewModel.isOffline()) {
      return;
    }
    viewModel.downloadData(false);
  }

  @NonNull
  @Override
  public String toString() {
    return TAG;
  }
}

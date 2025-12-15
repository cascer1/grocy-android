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

package eu.vobar.grocy.fragment.bottomSheetDialog;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import java.util.ArrayList;
import eu.vobar.grocy.Constants;
import eu.vobar.grocy.Constants.ARGUMENT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.activity.MainActivity;
import eu.vobar.grocy.adapter.StoreAdapter;
import eu.vobar.grocy.databinding.FragmentBottomsheetListSelectionBinding;
import eu.vobar.grocy.fragment.BaseFragment;
import eu.vobar.grocy.model.Store;
import eu.vobar.grocy.util.SortUtil;
import eu.vobar.grocy.util.UiUtil;
import eu.vobar.grocy.util.ViewUtil;

public class StoresBottomSheet extends BaseBottomSheetDialogFragment
    implements StoreAdapter.StoreAdapterListener {

  private final static String TAG = StoresBottomSheet.class.getSimpleName();

  private MainActivity activity;
  private FragmentBottomsheetListSelectionBinding binding;
  private ArrayList<Store> stores;

  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState
  ) {
    binding = FragmentBottomsheetListSelectionBinding.inflate(
        inflater, container, false
    );
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    setSkipCollapsedInPortrait();
    super.onViewCreated(view, savedInstanceState);

    activity = (MainActivity) requireActivity();
    Bundle bundle = requireArguments();

    ArrayList<Store> storesArg = bundle.getParcelableArrayList(Constants.ARGUMENT.STORES);
    assert storesArg != null;
    stores = new ArrayList<>(storesArg);

    SortUtil.sortStoresByName(stores, true);
    if (bundle.getBoolean(ARGUMENT.DISPLAY_EMPTY_OPTION, false)) {
      stores.add(0, new Store(-1, getString(R.string.subtitle_none_selected)));
    }
    int selected = bundle.getInt(Constants.ARGUMENT.SELECTED_ID, -1);

    ViewUtil.centerText(binding.textListSelectionTitle);
    binding.textListSelectionTitle.setText(activity.getString(R.string.property_stores));
    binding.recyclerListSelection.setLayoutManager(
        new LinearLayoutManager(activity, LinearLayoutManager.VERTICAL, false)
    );
    binding.recyclerListSelection.setItemAnimator(new DefaultItemAnimator());
    binding.recyclerListSelection.setAdapter(new StoreAdapter(
        stores,
        selected,
        bundle.getBoolean(ARGUMENT.NONE_SELECTABLE, false),
        bundle.getBoolean(ARGUMENT.DISPLAY_PIN_BUTTONS, false),
        bundle.getInt(ARGUMENT.CURRENT_PIN_ID, -1),
        this
    ));
  }

  @Override
  public void onItemRowClicked(Store store, boolean pinClicked) {
    BaseFragment currentFragment = activity.getCurrentFragment();
    currentFragment.selectStore(store, pinClicked);
    currentFragment.selectStore(store);
    dismiss();
  }

  @Override
  public void applyBottomInset(int bottom) {
    binding.recyclerListSelection.setPadding(
        binding.recyclerListSelection.getPaddingLeft(),
        binding.recyclerListSelection.getPaddingTop(),
        binding.recyclerListSelection.getPaddingRight(),
        UiUtil.dpToPx(activity, 8) + bottom
    );
  }

  @NonNull
  @Override
  public String toString() {
    return TAG;
  }
}
